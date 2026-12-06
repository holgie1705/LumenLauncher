package com.lumen.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** Favoriten bearbeiten = Reihen-Editor für die Reihe „favs“. */
@Composable
fun FavAppsDialog(vm: HomeViewModel, prefs: Prefs, apps: List<TvApp>, onClose: () -> Unit) =
    RowEditorDialog(vm, prefs, apps, rowId = "favs", onClose = onClose)

/**
 * Reihen-Editor: Name eingeben, Apps auswählen und ihre Reihenfolge festlegen.
 * rowId = null → neue Reihe anlegen (zuerst Name, darunter direkt die App-Auswahl).
 * Änderungen werden mit „Speichern“ bzw. Zurück übernommen, „Abbrechen“ verwirft sie.
 */
@Composable
fun RowEditorDialog(vm: HomeViewModel, prefs: Prefs, apps: List<TvApp>, rowId: String?, initialPkgs: List<String> = emptyList(), onClose: () -> Unit) {
    val existing = rowId?.let { id -> prefs.rows.firstOrNull { it.id == id } }
    val isFavs = rowId == "favs"
    val creating = existing == null
    var name by remember { mutableStateOf(existing?.shownTitle().orEmpty()) }
    val chosen = remember { mutableStateListOf<String>().apply { addAll(existing?.pkgs ?: initialPkgs) } }
    var query by remember { mutableStateOf("") }
    var editName by remember { mutableStateOf(creating) }
    var editQuery by remember { mutableStateOf(false) }
    val nameField = remember { FocusRequester() }
    val queryField = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    // Fokus: Textfeld beim Bearbeiten, danach zurück auf den Namen (bzw. „Speichern“ bei den Favoriten)
    LaunchedEffect(editName) { delay(if (editName) 80 else 150); runCatching { if (editName) nameField.requestFocus() else first.requestFocus() } }
    LaunchedEffect(editQuery) { if (editQuery) { delay(80); runCatching { queryField.requestFocus() } } }

    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    val addable = apps.filter { it.pkg !in chosen && (query.isBlank() || it.label.contains(query.trim(), ignoreCase = true)) }
        .sortedBy { it.label.lowercase() }

    fun save() {
        val title = name.trim().ifEmpty { t("Meine Reihe", "My row") }
        if (creating && chosen.isEmpty() && name.isBlank()) { onClose(); return }   // nichts eingegeben → nichts anlegen
        vm.saveRow(rowId, if (isFavs) existing?.title ?: title else title, chosen.toList())
        onClose()
    }

    val fieldMod = Modifier.fillMaxWidth().background(NeoGlass, RoundedCornerShape(14.dp)).border(2.dp, NeoYellow, RoundedCornerShape(14.dp)).padding(14.dp)
    Dialog(onDismissRequest = { save() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.also { spatialBlur(it) }?.setDimAmount(0f)
        NeoSheet(
            Ico.LIST,
            when { isFavs -> t("Favoriten-Apps", "Favorite apps"); creating -> t("Neue Reihe", "New row"); else -> t("Reihe bearbeiten", "Edit row") },
            t("Name eingeben, Apps unten antippen zum Hinzufügen, mit ▲ ▼ die Reihenfolge festlegen.", "Enter a name, tap apps below to add them, set the order with ▲ ▼."),
            width = 900.dp,
        ) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // ---- Name
                if (!isFavs) {
                    item(key = "name") {
                        if (editName) BasicTextField(
                            value = name, onValueChange = { name = it }, singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 19.sp), cursorBrush = SolidColor(NeoCyan),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { editName = false }),
                            modifier = fieldMod.focusRequester(nameField),
                        ) else SettingLine(t("Name der Reihe", "Row name"), name.ifEmpty { "—" }, Modifier.focusRequester(first)) { editName = true }
                    }
                }
                item(key = "actions") {
                    Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill(if (creating) t("Reihe anlegen", "Create row") else t("Speichern", "Save"), if (isFavs) Modifier.focusRequester(first) else Modifier) { save() }
                        Pill(t("Abbrechen", "Cancel")) { onClose() }
                    }
                }
                // ---- Apps in der Reihe (in ihrer Reihenfolge)
                item(key = "h_in") { SheetSection(t("In dieser Reihe · Reihenfolge", "In this row · order") + " (${chosen.size})") }
                if (chosen.isEmpty()) item(key = "empty") { Hint(t("Noch keine Apps – unten auswählen.", "No apps yet – pick some below.")) }
                itemsIndexed(chosen.toList(), key = { _, p -> "in_$p" }) { i, p ->
                    Row(Modifier.padding(end = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SettingLine("${i + 1}.  " + (byPkg[p]?.label ?: p), "", Modifier.weight(1f)) { }
                        Pill("▲") { if (i > 0) chosen.add(i - 1, chosen.removeAt(i)) }
                        Pill("▼") { if (i < chosen.lastIndex) chosen.add(i + 1, chosen.removeAt(i)) }
                        Pill(t("Entfernen", "Remove")) { chosen.remove(p) }
                    }
                }
                // ---- Apps hinzufügen
                item(key = "h_add") { SheetSection(t("Apps hinzufügen", "Add apps")) }
                item(key = "search") {
                    if (editQuery) BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 19.sp), cursorBrush = SolidColor(NeoCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { editQuery = false }),
                        modifier = fieldMod.focusRequester(queryField),
                    ) else SettingLine(t("Suche", "Search"), query.ifEmpty { "—" }) { editQuery = true }
                }
                items(addable, key = { "add_${it.pkg}" }) { a ->
                    SettingLine(a.label, t("+ hinzufügen", "+ add")) { chosen.add(a.pkg) }
                }
            }
        }
    }
}
