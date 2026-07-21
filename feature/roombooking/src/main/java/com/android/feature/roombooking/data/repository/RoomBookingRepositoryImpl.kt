package com.android.feature.roombooking.data.repository

import com.android.core.common.Resource
import com.android.feature.roombooking.data.mapper.RoomMappers
import com.android.feature.roombooking.data.remote.RoomBookingApiService
import com.android.feature.roombooking.data.remote.dto.BookingActionRequest
import com.android.feature.roombooking.data.remote.dto.BookingSlotDto
import com.android.feature.roombooking.data.remote.dto.CreateBookingRequest
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import retrofit2.HttpException
import java.io.IOException

class RoomBookingRepositoryImpl(
    private val apiService: RoomBookingApiService,
) : RoomBookingRepository {

    // Short in-memory caches. The rooms cache also backs the create-form dropdown so opening the
    // form after browsing doesn't refetch. Writes (create/cancel) invalidate the bookings cache.
    private var roomsCache: List<Room>? = null
    private var roomsCacheTs = 0L
    private var bookingsCache: List<RoomBooking>? = null
    private var bookingsCacheTs = 0L
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getBookableRooms(forceRefresh: Boolean): Resource<List<Room>> {
        if (!forceRefresh && isFresh(roomsCache, roomsCacheTs)) {
            return Resource.Success(roomsCache!!)
        }
        return try {
            val response = retryWithBackoff { apiService.getRooms() }
            if (!response.isSuccessful) {
                return Resource.Error(
                    RoomBookingErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
            val body = response.body() ?: return Resource.Error(RoomBookingErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
            }
            val rooms = RoomMappers.toRoomList(body)
            roomsCache = rooms
            roomsCacheTs = System.currentTimeMillis()
            Resource.Success(rooms)
        } catch (e: IOException) {
            Resource.Error(RoomBookingErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(RoomBookingErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMyBookings(forceRefresh: Boolean): Resource<List<RoomBooking>> {
        if (!forceRefresh && isFresh(bookingsCache, bookingsCacheTs)) {
            return Resource.Success(bookingsCache!!)
        }
        return try {
            val response = retryWithBackoff { apiService.getMyBookings() }
            if (!response.isSuccessful) {
                return Resource.Error(
                    RoomBookingErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
            val body = response.body() ?: return Resource.Error(RoomBookingErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
            }
            val bookings = RoomMappers.toBookingList(body)
            bookingsCache = bookings
            bookingsCacheTs = System.currentTimeMillis()
            Resource.Success(bookings)
        } catch (e: IOException) {
            Resource.Error(RoomBookingErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(RoomBookingErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun createBooking(
        roomId: String,
        purpose: String,
        startAt: String,
        endAt: String,
    ): Resource<List<RoomBooking>> {
        // No retry: a POST must not be blindly re-sent (would risk duplicate bookings).
        return try {
            val response = apiService.createBooking(
                CreateBookingRequest(
                    roomId = roomId,
                    purpose = purpose,
                    slots = listOf(BookingSlotDto(startAt = startAt, endAt = endAt)),
                )
            )
            when (response.code()) {
                200, 201 -> {
                    val created = response.body()?.let { RoomMappers.toBookingList(it) }.orEmpty()
                    bookingsCache = null // force the "my bookings" list to refetch and show the new one
                    Resource.Success(created)
                }
                409 -> Resource.Error(RoomBookingErrors.SLOT_CONFLICT)
                403 -> Resource.Error(RoomBookingErrors.NO_PERMISSION)
                401 -> Resource.Error(RoomBookingErrors.SESSION_EXPIRED)
                404 -> Resource.Error(RoomBookingErrors.NOT_FOUND)
                else -> Resource.Error(
                    RoomBookingErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
        } catch (e: IOException) {
            Resource.Error(RoomBookingErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(RoomBookingErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun cancelBooking(bookingId: String): Resource<RoomBooking> {
        return try {
            val response = apiService.performAction(
                bookingId = bookingId,
                request = BookingActionRequest(action = "cancel"),
            )
            if (!response.isSuccessful) {
                return when (response.code()) {
                    400 -> Resource.Error(RoomBookingErrors.INVALID_ACTION)
                    401 -> Resource.Error(RoomBookingErrors.SESSION_EXPIRED)
                    404 -> Resource.Error(RoomBookingErrors.NOT_FOUND)
                    else -> Resource.Error(
                        RoomBookingErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                    )
                }
            }
            val body = response.body() ?: return Resource.Error(RoomBookingErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
            }
            val dto = body.result ?: return Resource.Error(RoomBookingErrors.EMPTY_RESPONSE)
            val booking = RoomMappers.toBooking(dto)
                ?: return Resource.Error(RoomBookingErrors.UNEXPECTED_ERROR)
            bookingsCache = null // reflect the cancelled state on next load
            Resource.Success(booking)
        } catch (e: IOException) {
            Resource.Error(RoomBookingErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(RoomBookingErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
        }
    }

    private fun isFresh(cache: List<*>?, timestamp: Long): Boolean =
        cache != null && (System.currentTimeMillis() - timestamp) < cacheValidityDuration
}
