package com.arbdev.sapay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arbdev.sapay.ui.theme.BorderColor
import com.arbdev.sapay.ui.theme.PrimaryBlue
import com.arbdev.sapay.ui.theme.TextSecondary

/** Indikator langkah pembayaran: 1 Data, 2 Metode, 3 Bayar. */
@Composable
fun PaymentSteps(currentStep: Int, modifier: Modifier = Modifier) {
    val labels = listOf("Data", "Metode", "Bayar")
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val step = index + 1
            val active = step <= currentStep
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (active) PrimaryBlue else BorderColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = step.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) Color.White else TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (step == currentStep) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) PrimaryBlue else TextSecondary
            )
            if (index < labels.lastIndex) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(if (step < currentStep) PrimaryBlue else BorderColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}
