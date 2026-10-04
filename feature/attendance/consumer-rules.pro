# Consumer ProGuard rules for :feature:attendance.

# The offline queue, refused punches and punch evidence are saved on the phone as Gson JSON and
# read back by whichever build is installed next. R8 full mode drops @SerializedName from a field
# no rule keeps, and renames it by its position in the class, so without this an update reads the
# saved entries back with their fields shifted, or not at all.
-keepclassmembers class com.android.feature.attendance.data.local.AttendancePendingPunch { <fields>; }
-keepclassmembers class com.android.feature.attendance.data.local.AttendanceFailedPunch { <fields>; }
-keepclassmembers class com.android.feature.attendance.data.local.AttendancePunchEvidence { <fields>; }
