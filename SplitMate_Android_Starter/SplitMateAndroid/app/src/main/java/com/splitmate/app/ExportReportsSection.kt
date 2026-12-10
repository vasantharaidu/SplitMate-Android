package com.splitmate.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ExportReportsSection(
    group: Group,
    expenseCount: Int,
    onExportExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onShareCsv: () -> Unit,
    onShareBalanceSummary: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Export reports", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        Text("${group.name} • ${expenseCount} expenses")
        Button(onClick = onExportExcel, modifier = Modifier.fillMaxWidth()) {
            Text("Export Excel (.xlsx)")
        }
        Button(onClick = onExportPdf, modifier = Modifier.fillMaxWidth()) {
            Text("Export PDF")
        }
        OutlinedButton(onClick = onShareCsv, modifier = Modifier.fillMaxWidth()) {
            Text("Share CSV")
        }
        OutlinedButton(onClick = onShareBalanceSummary, modifier = Modifier.fillMaxWidth()) {
            Text("Share balance summary")
        }
        Text(
            "Choose a destination such as Downloads or Drive in the Android file picker.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
