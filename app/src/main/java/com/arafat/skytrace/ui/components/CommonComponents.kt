package com.arafat.skytrace.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.data.model.AltitudeUnit
import com.arafat.skytrace.data.model.DataStatus
import com.arafat.skytrace.data.model.DistanceUnit
import com.arafat.skytrace.data.model.SpeedUnit
import com.arafat.skytrace.ui.theme.AltCruiseGold
import com.arafat.skytrace.ui.theme.AltGroundGrey
import com.arafat.skytrace.ui.theme.AltHighIndigo
import com.arafat.skytrace.ui.theme.AltLowCyan
import com.arafat.skytrace.ui.theme.AltMidBlue
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.DelayedAmberBg
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.LiveEmeraldBg
import com.arafat.skytrace.ui.theme.NavyElevated
import com.arafat.skytrace.ui.theme.NavyPrimary
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.OfflineCoralBg
import com.arafat.skytrace.ui.theme.PureWhite
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.UnitFormatter
import kotlin.math.cos
import kotlin.math.sin

fun altitudeColor(aircraft: AircraftState): Color {
    if (aircraft.onGround) return AltGroundGrey
    val altM = aircraft.effectiveAltitudeM ?: return AltMidBlue
    return when {
        altM < 3048.0 -> AltLowCyan
        altM < 7620.0 -> AltMidBlue
        altM < 10668.0 -> AltHighIndigo
        else -> AltCruiseGold
    }
}

@Composable
fun SkytraceLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepNavy, NavyElevated)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            drawArc(
                color = SkyBlueLight.copy(alpha = 0.85f),
                startAngle = -145f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.82f, c.y - r * 0.82f),
                size = Size(r * 1.64f, r * 1.64f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
            drawCircle(
                color = SkyBlue.copy(alpha = 0.25f),
                radius = r * 0.92f,
                center = c,
                style = Stroke(width = 1.2f)
            )
        }
        Icon(
            imageVector = Icons.Rounded.AirplanemodeActive,
            contentDescription = "SKYTRACE Logo",
            tint = PureWhite,
            modifier = Modifier
                .size(size * 0.56f)
                .rotate(45f)
        )
    }
}

@Composable
fun LiveStatusPill(
    status: DataStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val (color, bg) = when (status) {
        DataStatus.LIVE -> LiveEmerald to LiveEmeraldBg
        DataStatus.DELAYED -> DelayedAmber to DelayedAmberBg
        DataStatus.OFFLINE -> OfflineCoral to OfflineCoralBg
    }

    val pulse = if (status == DataStatus.LIVE) {
        val transition = rememberInfiniteTransition(label = "live_pulse")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_alpha"
        )
        a
    } else 1f

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulse)
                    .background(color, CircleShape)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun StatMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AircraftRowCard(
    aircraft: AircraftState,
    altitudeUnit: AltitudeUnit,
    speedUnit: SpeedUnit,
    metadata: com.arafat.skytrace.data.model.AircraftMetadata? = null,
    distanceKm: Double? = null,
    distanceUnit: DistanceUnit = DistanceUnit.NAUTICAL_MILES,
    isFavourite: Boolean = false,
    onToggleFavourite: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = altitudeColor(aircraft)
    val modelLabel = metadata?.displayModel
    val airlineOrCountry = metadata?.operatorName?.takeIf { it.isNotBlank() } ?: aircraft.originCountry
    val regOrIcao = metadata?.registration?.takeIf { it.isNotBlank() } ?: aircraft.icao24.uppercase()
    val category = metadata?.category?.takeIf { it != com.arafat.skytrace.data.model.AircraftCategory.OTHER }
        ?: com.arafat.skytrace.data.model.AircraftClassifier.classify(
            metadata?.icaoTypeCode,
            metadata?.model,
            metadata?.operatorName,
            aircraft.category
        )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(
                        id = AircraftIcons.drawableFor(
                            category = category,
                            icaoTypeCode = metadata?.icaoTypeCode,
                            openSkyCategory = aircraft.category
                        )
                    ),
                    contentDescription = category.label,
                    tint = accent,
                    modifier = Modifier
                        .size(24.dp)
                        .rotate((aircraft.trueTrackDeg ?: 0.0).toFloat())
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = aircraft.displayCallsign,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!metadata?.icaoTypeCode.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = metadata!!.icaoTypeCode!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = if (aircraft.onGround) DelayedAmberBg else LiveEmeraldBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (aircraft.onGround) "GND" else "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aircraft.onGround) DelayedAmber else LiveEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (category != com.arafat.skytrace.data.model.AircraftCategory.OTHER) {
                        Text(
                            text = category.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = if (!modelLabel.isNullOrBlank()) {
                        "$modelLabel · $airlineOrCountry"
                    } else {
                        "$regOrIcao · $airlineOrCountry"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (aircraft.onGround) "On ground" else UnitFormatter.formatAltitude(aircraft.effectiveAltitudeM, altitudeUnit),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(text = "•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = UnitFormatter.formatSpeed(aircraft.velocityMs, speedUnit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                    if (distanceKm != null) {
                        Text(text = "•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = UnitFormatter.formatDistance(distanceKm, distanceUnit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            if (onToggleFavourite != null) {
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavourite) "Remove favourite" else "Save favourite",
                        tint = if (isFavourite) OfflineCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AirportPhotoThumbnail(
    airport: Airport,
    imageUrl: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(colors = listOf(DeepNavy, NavyPrimary, SkyBlue.copy(alpha = 0.65f)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalAirport,
            contentDescription = null,
            tint = PureWhite.copy(alpha = 0.25f),
            modifier = Modifier.size(36.dp)
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = airport.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TelemetryCell(
    label: String,
    value: String,
    subValue: String? = null,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subValue.isNullOrBlank()) {
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun VerticalRateBadge(verticalRateMs: Double?, altitudeUnit: AltitudeUnit) {
    val (icon, tint, label) = when {
        verticalRateMs == null -> Triple(Icons.Rounded.HorizontalRule, MaterialTheme.colorScheme.onSurfaceVariant, "Unavailable")
        verticalRateMs > 0.5 -> Triple(Icons.Rounded.ArrowUpward, LiveEmerald, "Climbing")
        verticalRateMs < -0.5 -> Triple(Icons.Rounded.ArrowDownward, DelayedAmber, "Descending")
        else -> Triple(Icons.Rounded.HorizontalRule, SkyBlue, "Level")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = "${UnitFormatter.formatVerticalRate(verticalRateMs, altitudeUnit)} · $label",
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AircraftCompassDial(
    headingDeg: Double?,
    modifier: Modifier = Modifier,
    @androidx.annotation.DrawableRes iconRes: Int? = null,
    primaryColor: Color = SkyBlueLight,
    ringColor: Color = SkyBlueLight.copy(alpha = 0.35f),
    textColor: Color = PureWhite,
    mutedTextColor: Color = PureWhite.copy(alpha = 0.72f)
) {
    Box(modifier = modifier.size(128.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 4.dp.toPx()
            drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(1.8.dp.toPx()))
            for (deg in 0 until 360 step 15) {
                val rad = Math.toRadians(deg.toDouble() - 90.0)
                val inner = if (deg % 90 == 0) radius - 10.dp.toPx() else if (deg % 45 == 0) radius - 7.dp.toPx() else radius - 4.dp.toPx()
                val start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat())
                val end = Offset(center.x + (radius * cos(rad)).toFloat(), center.y + (radius * sin(rad)).toFloat())
                drawLine(
                    color = if (deg == 0) primaryColor else ringColor,
                    start = start,
                    end = end,
                    strokeWidth = if (deg % 90 == 0) 2.2.dp.toPx() else 1.dp.toPx()
                )
            }
            if (headingDeg != null && headingDeg.isFinite()) {
                rotate(degrees = headingDeg.toFloat(), pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - radius + 7.dp.toPx())
                        lineTo(center.x - 5.5.dp.toPx(), center.y - radius + 17.dp.toPx())
                        lineTo(center.x + 5.5.dp.toPx(), center.y - radius + 17.dp.toPx())
                        close()
                    }
                    drawPath(path = path, color = primaryColor)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (iconRes != null) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(id = iconRes),
                    contentDescription = null,
                    tint = if (headingDeg != null) primaryColor else ringColor,
                    modifier = Modifier
                        .size(28.dp)
                        .rotate((headingDeg ?: 0.0).toFloat())
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AirplanemodeActive,
                    contentDescription = null,
                    tint = if (headingDeg != null) primaryColor else ringColor,
                    modifier = Modifier
                        .size(26.dp)
                        .rotate((headingDeg ?: 0.0).toFloat())
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = headingDeg?.let { "${it.toInt()}°" } ?: "N/A",
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "HDG",
                style = MaterialTheme.typography.labelSmall,
                color = mutedTextColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Interactive radar-styled world map preview displaying genuine OpenSky aircraft
 * at their actual WGS-84 coordinates (never fabricated dots).
 */
@Composable
fun RadarWorldMapPreview(
    aircraft: List<AircraftState>,
    status: DataStatus,
    scopeLabel: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sweepTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DeepNavy),
        border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Deep ocean gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF050F1E), Color(0xFF0B2240), Color(0xFF07162B))
                    )
                )

                // Latitude / Longitude graticule
                val gridColor = SkyBlueLight.copy(alpha = 0.08f)
                for (i in 1..5) {
                    val y = h * i / 6f
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                for (i in 1..9) {
                    val x = w * i / 10f
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }

                // Simplified world landmass silhouettes (equirectangular reference grid)
                val landColor = Color(0xFF153459).copy(alpha = 0.85f)
                fun pt(lon: Float, lat: Float): Offset =
                    Offset(((lon + 180f) / 360f) * w, ((90f - lat) / 180f) * h)
                fun poly(coords: List<Pair<Float, Float>>) {
                    if (coords.isEmpty()) return
                    val path = Path().apply {
                        val first = pt(coords[0].first, coords[0].second)
                        moveTo(first.x, first.y)
                        for (i in 1 until coords.size) {
                            val p = pt(coords[i].first, coords[i].second)
                            lineTo(p.x, p.y)
                        }
                        close()
                    }
                    drawPath(path, color = landColor)
                }
                // North America
                poly(listOf(-166f to 68f, -140f to 70f, -100f to 70f, -72f to 62f, -55f to 52f, -75f to 36f, -82f to 25f, -97f to 26f, -104f to 18f, -84f to 9f, -92f to 14f, -116f to 32f, -125f to 48f, -145f to 60f))
                // South America
                poly(listOf(-78f to 9f, -62f to 10f, -50f to 0f, -35f to -6f, -40f to -22f, -54f to -34f, -66f to -54f, -74f to -50f, -72f to -30f, -80f to -6f))
                // Europe
                poly(listOf(-10f to 37f, -9f to 44f, -5f to 48f, 8f to 55f, 10f to 62f, 28f to 70f, 44f to 66f, 42f to 50f, 30f to 42f, 22f to 38f, 10f to 44f, 0f to 39f))
                // Africa
                poly(listOf(-16f to 16f, -6f to 35f, 11f to 37f, 32f to 31f, 43f to 12f, 51f to 11f, 40f to -12f, 34f to -26f, 22f to -34f, 14f to -24f, 9f to 4f, -8f to 6f))
                // Asia
                poly(listOf(34f to 37f, 46f to 68f, 90f to 74f, 140f to 70f, 172f to 64f, 142f to 48f, 128f to 36f, 120f to 24f, 106f to 10f, 96f to 18f, 88f to 22f, 77f to 8f, 67f to 25f, 58f to 22f, 48f to 30f, 36f to 32f))
                // Australia
                poly(listOf(114f to -22f, 130f to -12f, 144f to -14f, 153f to -28f, 148f to -38f, 132f to -33f, 115f to -34f))

                // Subtle rotating radar ring centered on mid-screen
                val center = Offset(w * 0.5f, h * 0.52f)
                val maxR = h * 0.44f
                drawCircle(SkyBlueLight.copy(alpha = 0.14f), maxR, center, style = Stroke(1f))
                drawCircle(SkyBlueLight.copy(alpha = 0.08f), maxR * 0.6f, center, style = Stroke(1f))
                if (status == DataStatus.LIVE) {
                    rotate(sweepAngle, center) {
                        drawLine(
                            color = SkyBlueLight.copy(alpha = 0.35f),
                            start = center,
                            end = Offset(center.x + maxR, center.y),
                            strokeWidth = 2f
                        )
                    }
                }

                // Plot REAL OpenSky aircraft positions (sampled up to 400 for crisp preview speed)
                val positioned = aircraft.filter { it.hasPosition }
                val step = (positioned.size / 400).coerceAtLeast(1)
                for (i in positioned.indices step step) {
                    val ac = positioned[i]
                    val lat = ac.latitude ?: continue
                    val lon = ac.longitude ?: continue
                    val p = pt(lon.toFloat(), lat.toFloat())
                    val dotColor = if (ac.onGround) AltGroundGrey else SkyBlueLight
                    drawCircle(color = dotColor.copy(alpha = 0.9f), radius = if (ac.onGround) 2.2f else 3.2f, center = p)
                }
            }

            // Top overlay chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveStatusPill(status = status)
                Surface(
                    color = DeepNavy.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.16f))
                ) {
                    Text(
                        text = if (isLoading) "Updating..." else "${aircraft.count { it.hasPosition }} plotted",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Bottom gradient bar + CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, DeepNavy.copy(alpha = 0.92f))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live World Radar",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scopeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = SkyBlueLight
                        )
                    } else {
                        Surface(
                            color = SkyBlue,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Open Map",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = DeepNavy,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AviationEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
            lineHeight = 20.sp
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.clickable(onClick = onAction),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = DeepNavy,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun AirborneGroundSplitBar(
    airborne: Int,
    ground: Int,
    modifier: Modifier = Modifier
) {
    val total = (airborne + ground).coerceAtLeast(1)
    val airborneFraction = airborne.toFloat() / total.toFloat()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (airborne > 0) {
                Box(
                    modifier = Modifier
                        .weight(airborneFraction.coerceAtLeast(0.01f))
                        .fillMaxSize()
                        .background(SkyBlue)
                )
            }
            if (ground > 0) {
                Box(
                    modifier = Modifier
                        .weight((1f - airborneFraction).coerceAtLeast(0.01f))
                        .fillMaxSize()
                        .background(DelayedAmber)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(16.dp))
                Text(
                    text = "Airborne: $airborne (${(airborneFraction * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.FlightLand, contentDescription = null, tint = DelayedAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = "Ground: $ground (${((1f - airborneFraction) * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
