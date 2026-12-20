// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import io.github.pernambucopirate.enclosed.i18n.LocaleHelper
import android.content.Context
import androidx.compose.ui.res.stringResource
import io.github.pernambucopirate.enclosed.R
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.pernambucopirate.enclosed.data.AccessibilityKeeper
import io.github.pernambucopirate.enclosed.data.OwnerPolicy
import io.github.pernambucopirate.enclosed.data.UsageRepo

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    /** Incrementa a cada onResume para as telas reconferirem permissões. */
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            EnclosedTheme {
                var welcomed by remember { mutableStateOf(Onboarding.done(this)) }
                // Em tablets, dobráveis e paisagem o conteúdo fica centralizado com largura confortável.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(
                            Modifier
                                .widthIn(max = 840.dp)
                                .fillMaxSize()
                        ) {
                            if (welcomed) {
                                MainApp(resumeTick.intValue)
                            } else {
                                Box(Modifier.systemBarsPadding()) {
                                    WelcomeScreen(onContinue = {
                                        Onboarding.finish(this@MainActivity)
                                        welcomed = true
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue = resumeTick.intValue + 1
        AccessibilityKeeper.ensure(this)
        try {
            OwnerPolicy.sync(this) { UsageRepo.today(this).time }
        } catch (_: Exception) {
        }
    }
}

private sealed interface Screen {
    data object Tabs : Screen
    data class Edit(val ruleId: String?) : Screen
    data object Focus : Screen
    data object Purposes : Screen
    data object Lockdown : Screen
}

@Composable
fun MainApp(tick: Int) {
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    when (val s = screen) {
        is Screen.Edit -> {
            BackHandler { screen = Screen.Tabs }
            RuleEditorScreen(ruleId = s.ruleId, onClose = { screen = Screen.Tabs })
        }

        Screen.Focus -> {
            BackHandler { screen = Screen.Tabs }
            FocusScreen(onClose = { screen = Screen.Tabs })
        }

        Screen.Lockdown -> {
            BackHandler { screen = Screen.Tabs }
            LockdownScreen(onClose = { screen = Screen.Tabs })
        }

        Screen.Purposes -> {
            BackHandler { screen = Screen.Tabs }
            PurposesScreen(onClose = { screen = Screen.Tabs })
        }

        Screen.Tabs -> {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(Icons.Filled.Shield, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_home)) }
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_stats)) }
                        )
                        NavigationBarItem(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_protection)) }
                        )
                    }
                },
                floatingActionButton = {
                    if (tab == 0) {
                        ExtendedFloatingActionButton(
                            onClick = { screen = Screen.Edit(null) },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.new_rule)) }
                        )
                    }
                }
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    when (tab) {
                        0 -> HomeScreen(
                            tick = tick,
                            onEdit = { screen = Screen.Edit(it) },
                            onFocus = { screen = Screen.Focus },
                            onLockdown = { screen = Screen.Lockdown },
                            onProtection = { tab = 2 }
                        )

                        1 -> StatsScreen(tick, onPurposes = { screen = Screen.Purposes })
                        else -> ProtectionScreen(tick)
                    }
                }
            }
        }
    }
}
