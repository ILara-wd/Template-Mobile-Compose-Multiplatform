package com.invex.sportkid.feature.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invex.sportkid.core.designsystem.component.SkButton
import com.invex.sportkid.core.designsystem.component.SkButtonSize
import com.invex.sportkid.core.designsystem.component.SkIconCircle
import com.invex.sportkid.core.designsystem.component.SkPill
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SkElevation
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.PaymentStatus
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.colors
import com.invex.sportkid.core.ui.labelRes
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/** Total del periodo, barra apilada por deporte (de mayor a menor) y desglose con porcentaje. */
@Composable
internal fun TotalCard(expenses: List<ExpenseItem>) {
    val colors = MaterialTheme.colorScheme
    val total = expenses.sumOf { it.amountPesos }
    val bySport = expenses.groupBy { it.sport }.toList().sortedByDescending { (_, items) -> items.sumOf { it.amountPesos } }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerLowest, shadowElevation = SkElevation.card) {
        Box {
            // Halo decorativo en la esquina (Figma: "Ambient Sport Glow" con blur).
            val glow = colors.primary.copy(alpha = 0.08f)
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val radius = 96.dp.toPx()
                        drawCircle(
                            Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width, 0f), radius = radius),
                            radius = radius,
                            center = Offset(size.width, 0f),
                        )
                    },
            )
            Column(Modifier.padding(SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.expenses_total).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                            color = colors.onSurfaceVariant,
                        )
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.expenses_amount, total.grouped()),
                                style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-0.9).sp),
                                color = colors.onSurface,
                            )
                            Text(
                                stringResource(R.string.expenses_currency),
                                modifier = Modifier.padding(bottom = 6.dp),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.primary,
                            )
                        }
                    }
                    Surface(Modifier.size(48.dp), shape = MaterialTheme.shapes.medium, color = colors.primaryContainer, contentColor = colors.primary, shadowElevation = SkElevation.level1) {
                        Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_expenses_wallet), contentDescription = null) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(painterResource(R.drawable.ic_expenses_verified), contentDescription = null, tint = SportKidTheme.sportColors.success)
                    Text(pluralStringResource(R.plurals.expenses_count, expenses.size, expenses.size), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (total > 0) {
                    Row(
                        Modifier
                            .padding(top = SportKidTheme.spacing.lg)
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainer),
                    ) {
                        bySport.forEach { (sport, items) ->
                            Box(Modifier.weight(items.sumOf { it.amountPesos }.toFloat()).fillMaxHeight().background(sport.accent()))
                        }
                    }
                    Column(Modifier.padding(top = SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        bySport.forEach { (sport, items) -> BreakdownRow(sport, items, total) }
                    }
                }
            }
        }
    }
}

/** Renglón del desglose: punto y nombre del deporte, conceptos, monto y porcentaje del total. */
@Composable
private fun BreakdownRow(sport: Sport?, items: List<ExpenseItem>, total: Int) {
    val colors = MaterialTheme.colorScheme
    val amount = items.sumOf { it.amountPesos }
    val detail = items.map { it.category }.distinct().sortedBy { it.ordinal }
        .map { stringResource(it.labelRes) }
        .joinToString(stringResource(R.string.expenses_and))
        .replaceFirstChar { it.uppercase() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(sport.accent(), CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(sport?.labelRes ?: R.string.expenses_other_sport), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
        Spacer(Modifier.width(4.dp))
        Text(
            stringResource(R.string.expenses_detail, detail),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.expenses_amount_mxn, amount.grouped()),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface,
        )
        Text(
            stringResource(R.string.expenses_percent, (amount * 100f / total).roundToInt()),
            modifier = Modifier.width(32.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}

/** Alerta cálida de pendientes (M3 tonal): monto, concepto y "Pagar ahora". */
@Composable
internal fun PendingCard(pending: List<ExpenseItem>, athletes: Map<String, ExpenseAthlete>, onPay: (ExpenseItem) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val first = pending.first()
    val who = first.athleteIds.mapNotNull { athletes[it]?.firstName }.joinToString(stringResource(R.string.expenses_and))
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.tertiaryContainer, shadowElevation = SkElevation.card) {
        Column(Modifier.padding(SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkIconCircle(
                    icon = painterResource(R.drawable.ic_expenses_schedule),
                    contentDescription = null,
                    size = 32.dp,
                    containerColor = colors.tertiary,
                    iconTint = colors.onTertiary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.expenses_pending_title, stringResource(R.string.expenses_amount_mxn, pending.sumOf { it.amountPesos }.grouped())),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onTertiaryContainer,
                )
                SkPill(
                    stringResource(R.string.expenses_pending_badge),
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                    overline = true,
                    contentPadding = PaddingValues(horizontal = SportKidTheme.spacing.sm, vertical = 2.dp),
                )
            }
            val count = pluralStringResource(R.plurals.expenses_pending_count, pending.size, pending.size)
            val text = stringResource(R.string.expenses_pending_detail, count, first.title, who)
            Text(
                buildAnnotatedString {
                    append(text)
                    val start = text.lastIndexOf(who)
                    if (who.isNotEmpty() && start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + who.length)
                },
                modifier = Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.tertiary,
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                SkButton(
                    stringResource(R.string.expenses_pay_now),
                    onClick = { onPay(first) },
                    modifier = Modifier.height(32.dp),
                    leadingIcon = painterResource(R.drawable.ic_expenses_card),
                    size = SkButtonSize.Small,
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary,
                )
            }
        }
    }
}

@SkPreviews
@Composable
private fun ExpensesSummaryPreview() = SportKidTheme {
    val items = ExpensesSamples.expenses(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 7)).toItems()
    Column(Modifier.padding(SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.lg)) {
        TotalCard(items)
        PendingCard(items.filter { it.status == PaymentStatus.PENDING }, ExpensesSamples.athletes.associateBy { it.id }, onPay = {})
    }
}

/** Color de acento del deporte; sin deporte ("Otros") usa un neutro. */
@Composable
internal fun Sport?.accent(): Color = this?.colors()?.content ?: MaterialTheme.colorScheme.outline
