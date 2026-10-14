package io.github.lumkit.tweak.ui.screen.advance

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lumkit.tweak.LocalSnackBarHostState
import io.github.lumkit.tweak.common.feature.SavedWifi
import io.github.lumkit.tweak.common.feature.SavedWifiSecurity
import io.github.lumkit.tweak.common.feature.loadSavedWifiNetworks
import io.github.lumkit.tweak.common.utils.copyTextToClipboard
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_wifi
import tweak_alpha.shared.generated.resources.text_close
import tweak_alpha.shared.generated.resources.text_saved_wifi
import tweak_alpha.shared.generated.resources.text_saved_wifi_copied
import tweak_alpha.shared.generated.resources.text_saved_wifi_dialog_summary
import tweak_alpha.shared.generated.resources.text_saved_wifi_empty
import tweak_alpha.shared.generated.resources.text_saved_wifi_failed
import tweak_alpha.shared.generated.resources.text_saved_wifi_no_password
import tweak_alpha.shared.generated.resources.text_saved_wifi_open
import tweak_alpha.shared.generated.resources.text_saved_wifi_search
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_eap
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_open
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_owe
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_wep
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_wpa
import tweak_alpha.shared.generated.resources.text_saved_wifi_security_wpa3
import tweak_alpha.shared.generated.resources.text_saved_wifi_summary

internal suspend fun savedWifiPreferenceProvider() = Feature(
    title = getString(Res.string.text_saved_wifi),
    summary = getString(Res.string.text_saved_wifi_summary),
    item = {
        SavedWifiPreference(it)
    },
    icon = Res.drawable.ic_wifi,
    capabilities = setOf(Capability.ROOT_ONLY),
    defaultState = FeatureState.ENABLED,
    ruleDescription = null,
)

@Composable
private fun SavedWifiPreference(feature: Feature) {
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    var lock by remember { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var networks by remember { mutableStateOf<List<SavedWifi>>(emptyList()) }
    var request by remember { mutableIntStateOf(0) }

    ArrowPreference(
        title = feature.title,
        summary = feature.summary,
        onClick = {
            if (lock) return@ArrowPreference
            lock = true
            val token = request + 1
            request = token
            show = true
            loading = true
            query = ""
            networks = emptyList()
            scope.launch {
                val loaded = runCatching { loadSavedWifiNetworks() }
                if (token != request) return@launch
                loaded.onSuccess {
                    networks = it
                    loading = false
                }.onFailure {
                    loading = false
                    show = false
                    snackbarHostState.showSnackbar(getString(Res.string.text_saved_wifi_failed))
                }
                lock = false
            }
        },
        enabled = !lock,
        startAction = feature.icon?.let { icon ->
            {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    )

    SavedWifiDialog(
        show = show,
        loading = loading,
        query = query,
        networks = networks,
        onQueryChange = { query = it },
        onDismiss = {
            request += 1
            show = false
            lock = false
        },
        onCopy = { network ->
            val password = network.password
            scope.launch {
                if (password.isNullOrEmpty()) {
                    snackbarHostState.showSnackbar(getString(Res.string.text_saved_wifi_no_password))
                } else {
                    copyTextToClipboard(password, network.ssid)
                    snackbarHostState.showSnackbar(getString(Res.string.text_saved_wifi_copied))
                }
            }
        },
    )
}

@Composable
private fun SavedWifiDialog(
    show: Boolean,
    loading: Boolean,
    query: String,
    networks: List<SavedWifi>,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onCopy: (SavedWifi) -> Unit,
) {
    val filtered = networks.filter { network ->
        val keyword = query.trim()
        keyword.isEmpty() ||
            network.ssid.contains(keyword, ignoreCase = true) ||
            network.password.orEmpty().contains(keyword, ignoreCase = true)
    }
    OverlayDialog(
        title = stringResource(Res.string.text_saved_wifi),
        summary = stringResource(Res.string.text_saved_wifi_dialog_summary),
        show = show,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth().height(480.dp)) {
            when {
                loading -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator()
                }
                networks.isEmpty() -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.text_saved_wifi_empty),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
                else -> {
                    TextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.text_saved_wifi_search),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.fillMaxSize().weight(1f)) {
                        items(
                            items = filtered,
                            key = { "${it.ssid}\u0000${it.security}\u0000${it.password}" },
                        ) { network ->
                            SavedWifiRow(network = network, onClick = { onCopy(network) })
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onDismiss,
            ) {
                Text(text = stringResource(Res.string.text_close))
            }
        }
    }
}

@Composable
private fun SavedWifiRow(network: SavedWifi, onClick: () -> Unit) {
    val security = stringResource(network.security.label)
    val password = network.password?.takeIf { it.isNotEmpty() }
        ?: stringResource(Res.string.text_saved_wifi_open)
    SelectionContainer {
        Column(
            modifier = Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = network.ssid,
                style = MiuixTheme.textStyles.main,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = security,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
                Text(
                    text = password,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val SavedWifiSecurity.label: StringResource
    get() = when (this) {
        SavedWifiSecurity.Open -> Res.string.text_saved_wifi_security_open
        SavedWifiSecurity.Wep -> Res.string.text_saved_wifi_security_wep
        SavedWifiSecurity.Wpa -> Res.string.text_saved_wifi_security_wpa
        SavedWifiSecurity.Wpa3 -> Res.string.text_saved_wifi_security_wpa3
        SavedWifiSecurity.Enterprise -> Res.string.text_saved_wifi_security_eap
        SavedWifiSecurity.Owe -> Res.string.text_saved_wifi_security_owe
    }
