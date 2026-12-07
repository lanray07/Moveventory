@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moveventory.app.billing.BillingMessage

@Composable fun PremiumPanel(vm: AppViewModel, showTitle: Boolean = true) {
    val state by vm.billing.state.collectAsState()
    val message = when (state.message) {
        BillingMessage.UNAVAILABLE -> R.string.billing_unavailable
        BillingMessage.READY -> R.string.billing_ready
        BillingMessage.CHECKING -> R.string.billing_checking
        BillingMessage.ACTIVE -> R.string.billing_active
        BillingMessage.RESTORING -> R.string.billing_restoring
        BillingMessage.RESTORED -> R.string.billing_restored
        BillingMessage.NOT_OWNED -> R.string.billing_not_owned
        BillingMessage.PENDING -> R.string.billing_pending
        BillingMessage.FAILED -> R.string.billing_failed
        BillingMessage.VERIFYING -> R.string.billing_verifying
        BillingMessage.RETRY -> R.string.billing_retry
        BillingMessage.ALREADY_OWNED -> R.string.billing_already_owned
    }
    Panel {
        if (showTitle) Text(tr(R.string.premium), style = MaterialTheme.typography.titleLarge)
        Text(tr(R.string.billing_offer)); Text(tr(R.string.billing_features))
        Text(tr(R.string.billing_free, java.text.NumberFormat.getIntegerInstance(appLocale()).format(com.moveventory.app.billing.PremiumPolicy.FREE_BOXES)))
        Text(tr(R.string.billing_keep), style = MaterialTheme.typography.bodySmall)
        if (state.price.isNotBlank()) Text(tr(R.string.billing_price, android.text.BidiFormatter.getInstance(appLocale()).unicodeWrap(state.price)), style = MaterialTheme.typography.titleMedium)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(tr(if (state.premium) R.string.billing_active else message))
        if (state.premium && state.message == BillingMessage.RETRY) Text(tr(R.string.billing_retry))
        Text(tr(R.string.billing_network), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ vm.billing.purchase() }, enabled = state.productReady && !state.busy && !state.premium) { Text(tr(R.string.billing_buy)) }
            OutlinedButton({ vm.billing.refresh(true) }, enabled = !state.busy) { Text(tr(R.string.billing_restore)) }
        }
    }
}

@Composable fun PremiumDialog(vm: AppViewModel) {
    AlertDialog(onDismissRequest = { vm.showPremium.value = false }, title = { Text(tr(R.string.premium)) },
        text = { Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) { PremiumPanel(vm, false) } },
        confirmButton = { TextButton({ vm.showPremium.value = false }) { Text(tr(R.string.back)) } })
}
