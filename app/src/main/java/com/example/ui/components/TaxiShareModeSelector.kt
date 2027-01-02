package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaxiShareMode
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun TaxiShareModeSelector(
    selectedMode: TaxiShareMode,
    onSelectMode: (TaxiShareMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val privateTint by animateColorAsState(
        targetValue = if (selectedMode == TaxiShareMode.PRIVATE) activeColor else inactiveColor,
        label = "privateTint"
    )
    val sharedTint by animateColorAsState(
        targetValue = if (selectedMode == TaxiShareMode.SHARED) activeColor else inactiveColor,
        label = "sharedTint"
    )
    val thumbBias by animateFloatAsState(
        targetValue = if (selectedMode == TaxiShareMode.PRIVATE) -1f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbBias"
    )

    val privateLabel = tr("طاكسي\nخاص", "Taxi\nPrivatisé", "Private\nTaxi")
    val sharedLabel = tr("مشاركة\nالطاكسي", "Taxi\nPartagé", "Shared\nTaxi")
    val toggleContentDesc = if (selectedMode == TaxiShareMode.PRIVATE) {
        tr("الوضع المختار: طاكسي خاص. اضغط للتبديل إلى مشاركة الطاكسي", "Mode sélectionné : Taxi privatisé", "Selected: Private Taxi")
    } else {
        tr("الوضع المختار: مشاركة الطاكسي. اضغط للتبديل إلى طاكسي خاص", "Mode sélectionné : Taxi partagé", "Selected: Shared Taxi")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Start option: Private Taxi (Passenger hailing with bag)
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    role = Role.RadioButton,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = { onSelectMode(TaxiShareMode.PRIVATE) }
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("share_mode_private"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = privateLabel,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                fontWeight = if (selectedMode == TaxiShareMode.PRIVATE) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = privateTint,
                textAlign = TextAlign.Center
            )
            Box(modifier = Modifier.width(6.dp))
            HailingPassengerIcon(
                tint = privateTint,
                modifier = Modifier.size(30.dp)
            )
        }

        // Center option: Smooth horizontal pill toggle switch
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .width(68.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(
                    role = Role.Switch,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = {
                        onSelectMode(
                            if (selectedMode == TaxiShareMode.PRIVATE) TaxiShareMode.SHARED else TaxiShareMode.PRIVATE
                        )
                    }
                )
                .semantics { contentDescription = toggleContentDesc }
                .testTag("share_mode_switch"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment { size, space, layoutDirection ->
                            val xFloat = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                                -thumbBias
                            } else {
                                thumbBias
                            }
                            val x = ((space.width - size.width) / 2f * (1f + xFloat)).toInt()
                            val y = (space.height - size.height) / 2
                            androidx.compose.ui.unit.IntOffset(x, y)
                        })
                        .size(26.dp)
                        .shadow(elevation = 3.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(activeColor)
                )
            }
        }

        // End option: Shared Taxi (Front car with passengers inside)
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    role = Role.RadioButton,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = { onSelectMode(TaxiShareMode.SHARED) }
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("share_mode_shared"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharedCarPassengersIcon(
                tint = sharedTint,
                modifier = Modifier.size(32.dp)
            )
            Box(modifier = Modifier.width(6.dp))
            Text(
                text = sharedLabel,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                fontWeight = if (selectedMode == TaxiShareMode.SHARED) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = sharedTint,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HailingPassengerIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Head
        drawCircle(
            color = tint,
            radius = w * 0.085f,
            center = Offset(w * 0.50f, h * 0.21f)
        )

        // Raised hailing arm
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.36f),
            end = Offset(w * 0.24f, h * 0.16f),
            strokeWidth = w * 0.085f,
            cap = StrokeCap.Round
        )

        // Torso
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.42f, h * 0.32f),
            size = Size(w * 0.16f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )

        // Legs
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.60f),
            end = Offset(w * 0.46f, h * 0.87f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.54f, h * 0.60f),
            end = Offset(w * 0.54f, h * 0.87f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round
        )

        // Down arm holding suitcase
        drawLine(
            color = tint,
            start = Offset(w * 0.57f, h * 0.36f),
            end = Offset(w * 0.64f, h * 0.54f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )

        // Suitcase handle + body
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.60f, h * 0.54f),
            size = Size(w * 0.19f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRect(
            color = tint,
            topLeft = Offset(w * 0.66f, h * 0.49f),
            size = Size(w * 0.07f, h * 0.06f)
        )
    }
}

@Composable
private fun SharedCarPassengersIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Side mirrors
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.06f, h * 0.38f),
            size = Size(w * 0.10f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.84f, h * 0.38f),
            size = Size(w * 0.10f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )

        // Wheels
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.13f, h * 0.72f),
            size = Size(w * 0.13f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.74f, h * 0.72f),
            size = Size(w * 0.13f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )

        // Outer car silhouette (cabin + lower body)
        val bodyPath = Path().apply {
            moveTo(w * 0.25f, h * 0.18f)
            lineTo(w * 0.75f, h * 0.18f)
            lineTo(w * 0.85f, h * 0.44f)
            lineTo(w * 0.90f, h * 0.50f)
            lineTo(w * 0.90f, h * 0.74f)
            lineTo(w * 0.10f, h * 0.74f)
            lineTo(w * 0.10f, h * 0.50f)
            lineTo(w * 0.15f, h * 0.44f)
            close()
        }
        drawPath(
            path = bodyPath,
            color = tint
        )

        // Windshield cutout (surface-like contrast)
        val windshieldPath = Path().apply {
            moveTo(w * 0.28f, h * 0.24f)
            lineTo(w * 0.72f, h * 0.24f)
            lineTo(w * 0.78f, h * 0.43f)
            lineTo(w * 0.22f, h * 0.43f)
            close()
        }
        drawPath(
            path = windshieldPath,
            color = Color.White.copy(alpha = 0.90f)
        )

        // Three passengers silhouettes inside windshield
        // Left passenger
        drawCircle(color = tint, radius = w * 0.042f, center = Offset(w * 0.34f, h * 0.33f))
        drawOval(color = tint, topLeft = Offset(w * 0.26f, h * 0.37f), size = Size(w * 0.16f, h * 0.08f))
        // Center passenger
        drawCircle(color = tint, radius = w * 0.048f, center = Offset(w * 0.50f, h * 0.31f))
        drawOval(color = tint, topLeft = Offset(w * 0.41f, h * 0.36f), size = Size(w * 0.18f, h * 0.09f))
        // Right passenger
        drawCircle(color = tint, radius = w * 0.042f, center = Offset(w * 0.66f, h * 0.33f))
        drawOval(color = tint, topLeft = Offset(w * 0.58f, h * 0.37f), size = Size(w * 0.16f, h * 0.08f))

        // Windshield bottom frame reinforcement
        drawPath(
            path = windshieldPath,
            color = tint,
            style = Stroke(width = w * 0.025f, join = StrokeJoin.Round)
        )

        // Headlights + center grille plate
        drawOval(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.16f, h * 0.53f),
            size = Size(w * 0.14f, h * 0.08f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.70f, h * 0.53f),
            size = Size(w * 0.14f, h * 0.08f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.41f, h * 0.60f),
            size = Size(w * 0.18f, h * 0.06f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )
    }
}

@Composable
fun TaxiShareModeBadge(
    shareMode: TaxiShareMode,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val isPrivate = shareMode == TaxiShareMode.PRIVATE
    val bg = if (isPrivate) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        brand.emeraldOnline.copy(alpha = 0.14f)
    }
    val fg = if (isPrivate) {
        MaterialTheme.colorScheme.primary
    } else {
        brand.emeraldOnline
    }
    val label = if (isPrivate) {
        tr("طاكسي خاص", "Privatisé", "Private")
    } else {
        tr("مشاركة الطاكسي", "Partagé", "Shared")
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isPrivate) Icons.Rounded.Person else Icons.Rounded.Groups,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}
