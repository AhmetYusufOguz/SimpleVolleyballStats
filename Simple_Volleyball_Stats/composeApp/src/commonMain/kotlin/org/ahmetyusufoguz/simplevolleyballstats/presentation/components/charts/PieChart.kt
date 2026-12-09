package org.ahmetyusufoguz.simplevolleyballstats.presentation.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.CourtPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.ActionStats

/**
 * Pasta / Halka (Donut) grafik dilimi.
 */
data class PieSlice(
    val label: String,
    val value: Int,
    val color: Color
)

/**
 * DataVolley kalite renkleri (#, +, !, -, /, =).
 */
object DataVolleyColors {
    val Perfect = Color(0xFF1B5E20)   // # Koyu yeşil
    val Positive = Color(0xFF43A047)  // + Yeşil
    val Neutral = Color(0xFFFBC02D)   // ! Sarı/Amber
    val Negative = Color(0xFFFB8C00)  // - Turuncu
    val Overpass = Color(0xFFE53935)  // / Kırmızı
    val Error = Color(0xFF5D4037)     // = Koyu kahve
}

/**
 * Bir [ActionStats] nesnesini DataVolley kalite dilimlerine dönüştürür.
 */
fun ActionStats.toQualitySlices(): List<PieSlice> {
    if (total <= 0) return emptyList()
    return listOf(
        PieSlice("# Mükemmel", perfect, DataVolleyColors.Perfect),
        PieSlice("+ Pozitif", positive, DataVolleyColors.Positive),
        PieSlice("! Nötr", neutral, DataVolleyColors.Neutral),
        PieSlice("- Negatif", negative, DataVolleyColors.Negative),
        PieSlice("/ Blok/Karşıya", overpass, DataVolleyColors.Overpass),
        PieSlice("= Hata", error, DataVolleyColors.Error)
    ).filter { it.value > 0 }
}

/**
 * Harici kütüphane gerektirmeyen Canvas tabanlı Pasta / Donut grafiği ve açıklaması (legend).
 */
@Composable
fun PieChartWithLegend(
    slices: List<PieSlice>,
    modifier: Modifier = Modifier,
    chartSize: Dp = 110.dp,
    strokeWidth: Dp = 22.dp,
    centerTitle: String? = null,
    centerSubtitle: String? = null
) {
    val activeSlices = slices.filter { it.value > 0 }
    val total = activeSlices.sumOf { it.value }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(chartSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(strokeWidth / 2)) {
                val diameter = size.minDimension
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                val strokePx = strokeWidth.toPx()

                if (total <= 0) {
                    drawArc(
                        color = Color.LightGray.copy(alpha = 0.35f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                } else {
                    var startAngle = -90f
                    activeSlices.forEach { slice ->
                        val sweep = (slice.value.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }

            if (centerTitle != null || centerSubtitle != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (centerTitle != null) {
                        Text(
                            text = centerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (centerSubtitle != null) {
                        Text(
                            text = centerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Legend (Açıklama listesi)
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            if (total <= 0) {
                Text(
                    text = "Veri yok",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                activeSlices.forEach { slice ->
                    val pct = (slice.value * 100f / total).toInt()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(slice.color, CircleShape)
                        )
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "${slice.value} (%$pct)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pasör dağılımı için 6 bölgeli (Ön sıra: 4 - 3 - 2, Arka sıra: 5 - 6 - 1) mini saha ısı haritası.
 * Pas yoğunluğuna göre hücre rengi koyulaşır.
 */
@Composable
fun CourtZoneHeatMap(
    byZone: Map<CourtPosition, Int>,
    modifier: Modifier = Modifier
) {
    val total = byZone.values.sum()
    val maxCount = (byZone.values.maxOrNull() ?: 0).coerceAtLeast(1)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1B5E20).copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "── FİLE (Ön: 4 - 3 - 2) ──",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1B5E20),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // Ön sıra: 4, 3, 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    CourtPosition.POSITION_4 to "4 (Ön Sol)",
                    CourtPosition.POSITION_3 to "3 (Ön Orta)",
                    CourtPosition.POSITION_2 to "2 (Ön Sağ)"
                ).forEach { (pos, label) ->
                    val count = byZone[pos] ?: 0
                    val pct = if (total > 0) (count * 100 / total) else 0
                    val intensity = if (count > 0) (0.25f + 0.75f * (count.toFloat() / maxCount)) else 0.08f
                    ZoneHeatCell(
                        label = label,
                        count = count,
                        percentage = pct,
                        intensity = intensity,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Arka sıra: 5, 6, 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    CourtPosition.POSITION_5 to "5 (Arka Sol)",
                    CourtPosition.POSITION_6 to "6 (Arka Orta)",
                    CourtPosition.POSITION_1 to "1 (Arka Sağ)"
                ).forEach { (pos, label) ->
                    val count = byZone[pos] ?: 0
                    val pct = if (total > 0) (count * 100 / total) else 0
                    val intensity = if (count > 0) (0.25f + 0.75f * (count.toFloat() / maxCount)) else 0.08f
                    ZoneHeatCell(
                        label = label,
                        count = count,
                        percentage = pct,
                        intensity = intensity,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoneHeatCell(
    label: String,
    count: Int,
    percentage: Int,
    intensity: Float,
    modifier: Modifier = Modifier
) {
    val bgColor = if (count > 0) {
        Color(0xFF1E88E5).copy(alpha = intensity.coerceIn(0.15f, 0.95f))
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = if (count > 0 && intensity > 0.55f) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = textColor.copy(alpha = 0.85f)
            )
            Text(
                text = "%$percentage",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
            Text(
                text = "$count pas",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = textColor.copy(alpha = 0.9f)
            )
        }
    }
}
