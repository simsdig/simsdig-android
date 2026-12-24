package com.android.feature.roombooking.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedValue
import com.android.feature.roombooking.data.mapper.RoomMappers
import com.android.feature.roombooking.data.remote.RoomBookingApiService
import com.android.feature.roombooking.data.remote.dto.BookingActionRequest
import com.android.feature.roombooking.data.remote.dto.BookingDto
import com.android.feature.roombooking.data.remote.dto.CreateBookingRequest
import com.android.feature.roombooking.domain.model.BookingSlot
import com.android.feature.roombooking.domain.model.Room
import com.android.feature.roombooking.domain.model.RoomBooking
import com.android.feature.roombooking.domain.repository.RoomBookingRepository
import retrofit2.HttpException
import java.io.IOException

class RoomBookingRepositoryImpl(
    private val apiService: RoomBookingApiService,
    private val currentUserId: suspend () -> String?,
) : RoomBookingRepository {

    // Writes (create/cancel) invalidate the bookings cache.
    private val roomsCache = SessionScopedValue<List<Room>>(2 * 60 * 1000L) // 2 minutes
    private val bookingsCache = SessionScopedValue<List<RoomBooking>>(2 * 60 * 1000L)

    override suspend fun getBookableRooms(forceRefresh: Boolean): Resource<List<Room>> {
        if (!forceRefresh) {
            roomsCache.get()?.let { return Resource.Success(it) }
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
            roomsCache.put(rooms)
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
        if (!forceRefresh) {
            bookingsCache.get()?.let { return Resource.Success(it) }
        }
        return try {
            val userId = currentUserId() ?: return Resource.Error(RoomBookingErrors.USER_UNKNOWN)
            // Other people's rows are mixed in, so an own booking can sit on any page.
            val rows = mutableListOf<BookingDto>()
            var page = 1
            do {
                val response = retryWithBackoff { apiService.getMyBookings(page = page) }
                if (!response.isSuccessful) {
                    return Resource.Error(
                        RoomBookingErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                    )
                }
                val body = response.body() ?: return Resource.Error(RoomBookingErrors.EMPTY_RESPONSE)
                if (body.success != true) {
                    return Resource.Error(body.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
                }
                val pageRows = body.result.orEmpty()
                rows += pageRows
                page++
            } while (pageRows.isNotEmpty() && rows.size < (body.meta?.total ?: 0))
            val bookings = rows
                .filter { it.requestedBy?.id == userId }
                .distinctBy { it.id }
                .mapNotNull(RoomMappers::toBooking)
            bookingsCache.put(bookings)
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
        slots: List<BookingSlot>,
    ): Resource<List<RoomBooking>> {
        if (slots.isEmpty()) return Resource.Error(RoomBookingErrors.NO_SLOTS)
        // No retry: a POST must not be blindly re-sent (duplicate bookings).
        return try {
            val response = apiService.createBooking(
                CreateBookingRequest(
                    roomId = roomId,
                    purpose = purpose,
                    slots = slots.map(RoomMappers::toSlotDto),
                )
            )
            when (response.code()) {
                200, 201 -> {
                    val created = response.body()?.let { RoomMappers.toBookingList(it) }.orEmpty()
                    bookingsCache.clear() // force the "my bookings" list to refetch and show the new one
                    Resource.Success(created)
                }
                403 -> Resource.Error(RoomBookingErrors.NO_PERMISSION)
                401 -> Resource.Error(RoomBookingErrors.SESSION_EXPIRED)
                404 -> Resource.Error(RoomBookingErrors.NOT_FOUND)
                else -> Resource.Error(
                    RoomBookingErrors.createBookingError(response.code(), response.errorBody()?.string())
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
            bookingsCache.clear() // reflect the cancelled state on next load
            Resource.Success(booking)
        } catch (e: IOException) {
            Resource.Error(RoomBookingErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(RoomBookingErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: RoomBookingErrors.UNEXPECTED_ERROR)
        }
    }

}
