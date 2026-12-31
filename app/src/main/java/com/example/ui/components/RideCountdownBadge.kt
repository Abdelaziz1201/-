package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RIDE_REQUEST_TTL_MS
import com.example.data.RideRequest
import com.example.i18n.tr
import kotlinx.coroutines.delay

fun remainingRideMillis(ride: RideRequest, nowMs: Long = System.currentTimeMillis()): Long {
    val createdMs = ride.createdAt?.toDate()?.time ?: nowMs
    val elapsed = (nowMs - createdMs).coerceAtLeast(0L)
    return (RIDE_REQUEST_TTL_MS - elapsed).coerceAtLeast(0L)
}

fun isRideExpired(ride: RideRequest, nowMs: Long = System.currentTimeMillis()): Boolean {
    val createdMs = ride.createdAt?.toDate()?.time ?: return false
    return (nowMs - createdMs) >= RIDE_REQUEST_TTL_MS
}

@Composable
fun RideCountdownBadge(
    ride: RideRequest,
    onExpired: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var remainingMs by remember(ride.id, ride.createdAt) {
        mutableLongStateOf(remainingRideMillis(ride))
    }
    var notifiedExpired by remember(ride.id) { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(ride.id, ride.createdAt) {
        while (true) {
            val left = remainingRideMillis(ride)
            remainingMs = left
            if (left <= 0L) {
                if (!notifiedExpired) {
                    notifiedExpired = true
                    onExpired?.invoke()
                }
                break
            }
            delay(1000L)
        }
    }

    val totalSeconds = (remainingMs / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val timeText = if (totalSeconds > 0) {
        "%02d:%02d".format(minutes, seconds)
    } else {
        tr("منتهي", "Expiré", "Expired")
    }

    val badgeColor = when {
        totalSeconds <= 60 -> MaterialTheme.colorScheme.error
        totalSeconds <= 120 -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier.testTag("ride_countdown_${ride.id}"),
        shape = RoundedCornerShape(50),
        color = badgeColor.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
    }
}
