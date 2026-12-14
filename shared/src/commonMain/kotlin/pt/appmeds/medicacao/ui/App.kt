package pt.appmeds.medicacao.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.appmeds.medicacao.data.Medication

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Hoje", Icons.Filled.Home),
    MEDS("Medicamentos", Icons.Filled.List),
    STOCK("Stock e receitas", Icons.Filled.ShoppingCart),
    HISTORY("Histórico", Icons.Filled.DateRange),
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF00696B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9CF1F2),
    onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF4A6363),
    tertiary = Color(0xFF4B607C),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF80D4D5),
    onPrimary = Color(0xFF003737),
    primaryContainer = Color(0xFF004F50),
    onPrimaryContainer = Color(0xFF9CF1F2),
    secondary = Color(0xFFB0CCCB),
    tertiary = Color(0xFFB3C8E8),
    error = Color(0xFFFFB4AB),
)

@Composable
fun MedicacaoTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

/** Ecrã principal da app, partilhado entre plataformas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(viewModel: AppViewModel, dark: Boolean = false, header: @Composable () -> Unit = {}) {
    MedicacaoTheme(dark) {
        val state by viewModel.state.collectAsStateWithLifecycle()
        val confirm by viewModel.confirm.collectAsStateWithLifecycle()
        val message by viewModel.message.collectAsStateWithLifecycle()
        var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
        var editing by remember { mutableStateOf<MedicationForm?>(null) }
        val snackbar = remember { SnackbarHostState() }

        LaunchedEffect(message) {
            message?.let {
                snackbar.showSnackbar(it)
                viewModel.clearMessage()
            }
        }

        val form = editing
        if (form != null) {
            EditMedicationScreen(
                initial = form,
                today = state.now.date,
                otherMedications = state.medications.filter { it.id != form.id },
                onCancel = { editing = null },
                onSave = { med -> viewModel.save(med) { editing = null } },
                onArchive = if (form.id != 0L) ({ viewModel.archive(form.id); editing = null }) else null,
            )
            return@MedicacaoTheme
        }

        val edit: (Medication?) -> Unit = { med -> editing = med?.let { MedicationForm.from(it) } ?: MedicationForm() }

        Scaffold(
            topBar = { TopAppBar(title = { Text(tab.label) }) },
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (tab == Tab.MEDS || (tab == Tab.TODAY && state.medications.isEmpty())) {
                    FloatingActionButton(onClick = { edit(null) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Adicionar medicamento")
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label, maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            val modifier = Modifier.padding(padding)
            when (tab) {
                Tab.TODAY -> TodayScreen(state, viewModel, header, modifier, onAddFirst = { edit(null) })
                Tab.MEDS -> MedicationsScreen(state, onEdit = { edit(it) }, modifier)
                Tab.STOCK -> StockScreen(state, viewModel, modifier)
                Tab.HISTORY -> HistoryScreen(state, viewModel, modifier)
            }
        }

        confirm?.let { req ->
            AlertDialog(
                onDismissRequest = viewModel::dismissConfirm,
                title = { Text("Atenção") },
                text = { Text(req.message) },
                confirmButton = {
                    TextButton(onClick = { viewModel.take(req.medication, req.scheduledAt, force = true) }) {
                        Text("Registar mesmo assim")
                    }
                },
                dismissButton = { TextButton(onClick = viewModel::dismissConfirm) { Text("Cancelar") } },
            )
        }
    }
}
