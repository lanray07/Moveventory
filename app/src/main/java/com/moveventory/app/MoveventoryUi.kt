@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.moveventory.app.data.*
import com.moveventory.app.domain.*
import com.moveventory.app.labels.*
import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
val Slate = Color(0xFF17384A)
val Teal = Color(0xFF217565)
val Sand = Color(0xFFF0E1CB)
val Ivory = Color(0xFFFAF8F3)

// Android Dialog supplies its own platform context/configuration. Keep the
// user's selected resource context in an app-owned local across dialog roots.
private val LocalMoveventoryContext = staticCompositionLocalOf<android.content.Context?> { null }

@Composable fun tr(@StringRes id: Int, vararg args: Any): String {
    LocalConfiguration.current
    val context = LocalMoveventoryContext.current ?: LocalContext.current
    return if(args.isEmpty()) context.getString(id) else context.getString(id, *args)
}

@Composable fun appLocale(): Locale = (LocalMoveventoryContext.current ?: LocalContext.current).resources.configuration.locales[0]

@Composable fun countText(id: Int, count: Int): String {
    LocalConfiguration.current
    return (LocalMoveventoryContext.current ?: LocalContext.current).resources.getQuantityString(id, count, count)
}

fun statusResource(status:String):Int = when(status) {
        "PLANNED" -> R.string.status_PLANNED; "PACKING" -> R.string.status_PACKING; "PACKED" -> R.string.status_PACKED
        "SEALED" -> R.string.status_SEALED; "READY" -> R.string.status_READY; "LOADED" -> R.string.status_LOADED
        "IN_TRANSIT" -> R.string.status_IN_TRANSIT; "DELIVERED" -> R.string.status_DELIVERED; "STORAGE" -> R.string.status_STORAGE
        "UNPACKING" -> R.string.status_UNPACKING; "UNPACKED" -> R.string.status_UNPACKED; "DAMAGED" -> R.string.status_DAMAGED
        "ARCHIVED" -> R.string.status_ARCHIVED; else -> R.string.status_UNACCOUNTED
    }
@Composable fun statusText(status: String): String = tr(statusResource(status))

@Composable fun MoveventoryApp(vm: AppViewModel, activity: MainActivity) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    LaunchedEffect(settings.appLock) {
        if(settings.appLock) activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
    val original = LocalContext.current
    val configuration = Configuration(LocalConfiguration.current).apply { if (settings.locale.isNotBlank()) setLocale(Locale.forLanguageTag(settings.locale)) }
    val context = remember(original, settings.locale) { original.createConfigurationContext(configuration) }
    val dark = settings.dark
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF8BD5BF), background = Color(0xFF111E24), surface = Color(0xFF19292F), secondaryContainer = Color(0xFF344F48))
        else lightColorScheme(primary = Teal, onPrimary = Color.White, secondary = Slate, background = Ivory, surface = Color.White,
            surfaceVariant = Color(0xFFF1EEE7), secondaryContainer = Sand, onSecondaryContainer = Slate)
    CompositionLocalProvider(LocalMoveventoryContext provides context, LocalContext provides context, LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(colorScheme = scheme, typography = Typography()) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if(!activity.settingsLoaded) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) { CircularProgressIndicator() }
                else if(!activity.unlocked) Column(Modifier.fillMaxSize().padding(32.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(tr(R.string.locked)); Text(tr(R.string.app_lock_note))
                    if(activity.lockAvailable()) Button({ activity.unlock() }) { Text(tr(R.string.unlock)) }
                    else Button({ activity.openLockSettings() }) { Text(tr(R.string.app_lock)) }
                    val failed by vm.error.collectAsStateWithLifecycle()
                    if(failed) Notice(tr(R.string.error_title),tr(R.string.error_body)) { vm.error.value=false }
                } else AppContent(vm, activity)
            }
        }
    }
}

@Composable private fun AppContent(vm: AppViewModel, activity: MainActivity) {
    val data by vm.snapshot.collectAsStateWithLifecycle(); val project by vm.project.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle(); val scanIssue by vm.scanIssue.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle(); val boxId by vm.openedBox.collectAsStateWithLifecycle()
    val premiumDialog by vm.showPremium.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }; var labels by rememberSaveable { mutableStateOf(false) }
    var createProject by remember { mutableStateOf(false) }; var createBox by remember { mutableStateOf(false) }
    var voiceConsent by remember { mutableStateOf(false) }
    val navIds = listOf(R.string.dashboard, R.string.boxes, R.string.rooms, R.string.tasks, R.string.more)
    val navIcons = listOf(Icons.Outlined.Home, Icons.Outlined.Inventory2, Icons.Outlined.GridView, Icons.Outlined.Checklist, Icons.Outlined.MoreHoriz)
    val openFinder = { vm.openedBox.value = null; labels = false; page = 1 }
    BackHandler(enabled=labels || boxId!=null || page!=0) {
        if(labels) labels=false else if(boxId!=null) vm.openedBox.value=null else page=0
    }
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val wide = maxWidth >= 840.dp
        Row {
            if (wide) NavigationRail(Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surface) {
                Spacer(Modifier.height(20.dp)); Icon(Icons.Outlined.Inventory2, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(28.dp))
                navIds.forEachIndexed { i, id -> NavigationRailItem(selected = page == i && !labels, onClick = { page = i; labels = false; vm.openedBox.value = null },
                    icon = { Icon(navIcons[i], tr(id)) }, label = { Text(tr(id)) }, modifier = Modifier.padding(vertical = 8.dp)) }
            }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = if(wide) 28.dp else 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("MOVEVENTORY", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.primary); ProjectPicker(data.projects, project, { vm.selectedProject.value = it.id; vm.openedBox.value = null }, { createProject = true }) }
                    IconButton(onClick = { vm.showPremium.value = true }) { Icon(Icons.Outlined.StarOutline, tr(R.string.premium)) }
                    IconButton(onClick = { voiceConsent = true }) { Icon(Icons.Outlined.MicNone, tr(R.string.voice)) }
                    IconButton(onClick = { activity.scan() }) { Icon(Icons.Outlined.QrCodeScanner, tr(R.string.scan)) }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (project == null) Welcome(vm,activity) { createProject = true }
                    else if (labels) LabelStudio(data, project!!, { labels = false }, activity, boxId)
                    else if (boxId != null && data.boxes.any { it.id == boxId }) BoxDetail(data.boxes.first { it.id == boxId }, data, vm, activity,
                        onBack = { vm.openedBox.value = null }, onLabels = { labels = true })
                    else when (page) {
                        0 -> Dashboard(data, project!!, openFinder, { createBox = true }, { labels = true }, { page = 3 }, vm)
                        1 -> FinderScreen(vm, data, project!!, { createBox = true }, { labels = true })
                        2 -> RoomsScreen(data, project!!, vm)
                        3 -> TasksScreen(data, project!!, vm, activity)
                        4 -> MoreScreen(data, project!!, vm, activity)
                    }
                }
                if (!wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    navIds.forEachIndexed { i, id -> NavigationBarItem(page == i && !labels, { page = i; labels = false; vm.openedBox.value = null },
                        icon = { Icon(navIcons[i], null) }, label = { Text(tr(id), maxLines = 1, style = MaterialTheme.typography.labelSmall) }) }
                }
            }
        }
    }
    if(createProject) ProjectForm(onDismiss = { createProject = false }) { name, date, planned, currency, budget ->
        vm.createProject(name, date, planned, currency, budget); createProject = false
    }
    if(createBox && project != null) BoxForm(null, { createBox = false }) { name, prefix, source, destination, fragile, heavy, first, notes ->
        vm.run { val b = vm.repository.createBox(project!!.id, name, prefix, source, destination, fragile, heavy, first)
            if (notes.isNotBlank()) vm.repository.saveBox(b.copy(notes = notes)); vm.openedBox.value = b.id }
        createBox = false
    }
    if(error) Notice(tr(R.string.error_title), tr(R.string.error_body)) { vm.error.value = false }
    if(premiumDialog) PremiumDialog(vm)
    if(scanIssue) Notice(tr(R.string.scan), tr(R.string.scan_unavailable)) { vm.scanIssue.value = false; openFinder() }
    if(voiceConsent) Confirm(tr(R.string.voice), tr(R.string.voice_notice), { voiceConsent = false }) { voiceConsent = false; activity.voice() }
    if(activity.listening) AlertDialog(onDismissRequest = { activity.cancelVoice() }, title = { Text(tr(R.string.listening)) },
        confirmButton = { TextButton({ activity.cancelVoice() }) { Text(tr(R.string.stop)) } })
    if(activity.voiceUnavailable) Notice(tr(R.string.voice), tr(R.string.voice_unavailable)) { activity.voiceUnavailable = false; openFinder() }
    activity.transcript?.let { value ->
        val boxes=data.boxes.filter { it.projectId==project?.id && it.status!="ARCHIVED" }
        val searchCommand=tr(R.string.command_search); val addCommand=tr(R.string.command_add); val statusCommand=tr(R.string.command_status)
        val statusLabels=BoxStatus.entries.associate { it.name to statusText(it.name) }
        val proposal=remember(value,appLocale(),project?.id) { com.moveventory.app.domain.VoiceCommands.parse(value,
            com.moveventory.app.domain.VoiceLexicon(searchCommand,addCommand,statusCommand,statusLabels),boxes.map { it.code }) }
        var edited by remember(value) { mutableStateOf(proposal?.text?.takeIf { it.isNotEmpty() } ?: value) }; var action by remember(value) { mutableStateOf(proposal?.action ?: "SEARCH") }
        var target by remember(value) { mutableStateOf(boxes.find { it.code==proposal?.boxCode }?.id ?: boxId ?: boxes.firstOrNull()?.id.orEmpty()) }
        var quantity by remember(value) { mutableStateOf(proposal?.quantity?.toString() ?: "1") }; var status by remember(value) { mutableStateOf(proposal?.status ?: "PACKING") }
        val box=boxes.find { it.id==target }
        val valid=edited.isNotBlank() && (action=="SEARCH" || (box!=null && (action!="ADD" || (edited.length<=160 && quantity.toIntOrNull() in 1..1000000)) && (action!="STATUS" || MovementPolicy.allowed(box.status,status,false))))
        FormDialog(tr(R.string.review_command), { activity.transcript = null }, {
            when(action) {
                "ADD"->vm.run { vm.repository.saveItem(Item(boxId=requireNotNull(box).id,name=edited.trim(),quantity=quantity.toInt())) }
                "STATUS"->vm.run { vm.repository.saveBox(requireNotNull(box).copy(status=status)) }
                else->{ vm.query.value=edited.take(160); openFinder() }
            }; activity.transcript=null
        },tr(if(action=="SEARCH") R.string.search_button else R.string.save),valid=valid) {
            if(proposal!=null) Text(tr(R.string.transcript)+": "+value)
            Choice(tr(R.string.voice_action),action,listOf("SEARCH" to tr(R.string.search_button),"ADD" to tr(R.string.new_item),"STATUS" to tr(R.string.status_change))) { action=it }
            Field(tr(if(action=="ADD") R.string.item_name else R.string.transcript), edited, { edited = it })
            if(action!="SEARCH") Choice(tr(R.string.boxes),target,boxes.map { it.id to "${it.code} · ${it.name}" }) { target=it }
            if(action=="ADD") Field(tr(R.string.quantity),quantity,{ quantity=it },true)
            if(action=="STATUS") { Text(tr(R.string.confirm_status)); Choice(tr(R.string.status),status,BoxStatus.entries.map { it.name to statusText(it.name) }) { status=it } }
            Text(tr(R.string.voice_action_note))
            Text(tr(R.string.voice_command_help,searchCommand,addCommand,statusCommand))
        }
    }
    PhotoEditor(activity)
    activity.tripScanReview?.let { (trip,id,delivery)->data.boxes.find { it.id==id }?.let { b->Confirm(b.code,tr(if(delivery) R.string.confirm_delivery else R.string.confirm_load),{ activity.tripScanReview=null }) { vm.run { vm.repository.recordShipment(trip,id,delivery) }; activity.tripScanReview=null } } }
    activity.restorePreview?.let { preview -> Confirm(tr(R.string.restore_confirm), tr(R.string.restore_detail, preview.projects.size, preview.boxes.size),
        { activity.restorePreview = null }) { vm.run { vm.repository.restore(preview); vm.selectedProject.value = ""; vm.openedBox.value = null }; activity.restorePreview = null } }
}

@Composable private fun ProjectPicker(projects: List<Project>, selected: Project?, choose: (Project) -> Unit, create: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
            Text(selected?.name ?: tr(R.string.new_project), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Icon(Icons.Outlined.ExpandMore, tr(R.string.project_selection))
        }
        DropdownMenu(expanded, { expanded = false }) {
            projects.forEach { p -> DropdownMenuItem(text = { Text(p.name + if(p.archived) " · ${tr(R.string.archived)}" else "") }, onClick = { choose(p); expanded = false }) }
            DropdownMenuItem(text = { Text(tr(R.string.new_project)) }, leadingIcon = { Icon(Icons.Outlined.Add, null) }, onClick = { expanded = false; create() })
        }
    }
}

@Composable private fun Welcome(vm:AppViewModel,activity:MainActivity,create: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }; val settings by vm.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.onboarding_packing), null, Modifier.fillMaxWidth().heightIn(max = 220.dp))
        Spacer(Modifier.height(24.dp)); Text(tr(when(step) { 0->R.string.welcome; 1->R.string.onboarding_labels; else->R.string.onboarding_preferences }), style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Serif)
        Text(tr(when(step) { 0->R.string.welcome_body; 1->R.string.onboarding_privacy; else->R.string.onboarding_voice }),Modifier.padding(vertical=20.dp))
        if(step==2) {
            Choice(tr(R.string.language),settings.locale,listOf("" to tr(R.string.system_language))+supportedLocales.map { it to java.util.Locale.forLanguageTag(it).getDisplayName(java.util.Locale.forLanguageTag(it)) }) { vm.setting("locale",it) }
            Toggle(tr(R.string.dark_mode),settings.dark,{ vm.setting("dark",it) }); Toggle(tr(R.string.speak_enabled),settings.spoken,{ vm.setting("spoken",it) })
        }
        Button({ if(step<2) step++ else create() },Modifier.heightIn(min=52.dp)) { Text(tr(if(step==2) R.string.new_project else R.string.next_step)) }
        if(step>0) TextButton({ step-- }) { Text(tr(R.string.back)) }
    }
}

@Composable fun PageTitle(title: String, subtitle: String = "") {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium)
    if (subtitle.isNotBlank()) Text(subtitle, Modifier.padding(top = 6.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable private fun Dashboard(data: Snapshot, project: Project, finder: () -> Unit, newBox: () -> Unit, labels: () -> Unit, tasks: () -> Unit, vm: AppViewModel) {
    val boxes = data.boxes.filter { it.projectId == project.id && it.status != "ARCHIVED" }
    val first=boxes.filter { b->b.openFirst || data.planning.boxPlans.any { it.boxId==b.id && it.priority in listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY") } }
    val packed = boxes.count { it.status in packedStatuses }
    val taskList = data.tasks.filter { it.projectId == project.id }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            val days = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(project.movingDate)).toInt() }.getOrNull()
            PageTitle(if(days == null) tr(R.string.no_date) else if(days > 0) countText(R.plurals.days_until_count, days) else if(days == 0) tr(R.string.today) else countText(R.plurals.days_since_count, -days), tr(R.string.tagline))
        }
        item { Surface(shape = RoundedCornerShape(24.dp), color = Slate) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(tr(R.string.readiness), color = Color(0xFFC1DFD3), style = MaterialTheme.typography.labelLarge)
                Text(countText(R.plurals.boxes_count, boxes.size), color = Color.White, style = MaterialTheme.typography.headlineLarge)
                val percent = percentage(packed, project.plannedBoxes)
                if(percent != null) LinearProgressIndicator(progress = { percent / 100f }, Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF8BD5BF), trackColor = Color(0xFF355463))
                Text(if(project.plannedBoxes != null) tr(R.string.progress, packed, project.plannedBoxes) else tr(R.string.unknown_total, packed), color = Color.White)
                Text(tr(R.string.task_progress, taskList.count { it.done }, taskList.size), color = Color(0xFFCFDBE1))
            }
        } }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(finder) { Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(6.dp)); Text(tr(R.string.finder)) }
            OutlinedButton(newBox) { Icon(Icons.Outlined.Add, null); Text(tr(R.string.new_box)) }
            OutlinedButton(labels, enabled = boxes.isNotEmpty()) { Icon(Icons.Outlined.Print, null); Spacer(Modifier.width(6.dp)); Text(tr(R.string.labels)) }
        } }
        item { Panel { Text(tr(R.string.outstanding), style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("LOADED" to R.string.loaded, "DELIVERED" to R.string.delivered, "UNPACKED" to R.string.unpacked).forEach { (s,id) ->
                Column { Text(NumberFormat.getIntegerInstance(appLocale()).format(boxes.count { it.status == s }), style = MaterialTheme.typography.headlineMedium); Text(tr(id)) }
                }
            }
            Text(tr(R.string.offline_search_note), style = MaterialTheme.typography.bodySmall)
        } }
        item { Panel {
            Text(tr(R.string.open_first), style = MaterialTheme.typography.titleLarge)
            first.take(4).forEach { b -> TextButton({ vm.openedBox.value = b.id }) { Text("${b.code} · ${b.name}") } }
            if(first.isEmpty()) Text(tr(R.string.no_matches), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        item { Panel {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(R.string.next_tasks), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); TextButton(tasks) { Text(tr(R.string.tasks)) } }
            if(taskList.none { !it.done }) Text(tr(R.string.empty_tasks))
            taskList.filter { !it.done }.take(4).forEach { task -> Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(task.done, { vm.run { vm.repository.dao.task(task.copy(done = it)) } }); Text(task.title)
            } }
        } }
    }
}

@Composable private fun FinderScreen(vm: AppViewModel, data: Snapshot, project: Project, newBox: () -> Unit, labels: () -> Unit) {
    val query by vm.query.collectAsStateWithLifecycle(); val filters by vm.filter.collectAsStateWithLifecycle()
    val hits by vm.results.collectAsStateWithLifecycle(); val settings by vm.settings.collectAsStateWithLifecycle()
    var advanced by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        PageTitle(tr(R.string.finder), tr(R.string.finder_note))
        OutlinedTextField(query, { vm.query.value = it.take(160) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true,
            placeholder = { Text(tr(R.string.finder_hint)) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = { if(query.isNotEmpty()) IconButton({ vm.query.value = "" }) { Icon(Icons.Outlined.Close, tr(R.string.reset)) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { vm.rememberSearch(); keyboard?.hide(); focusManager.clearFocus() }))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filters == FinderFilter(), { vm.filter.value = FinderFilter() }, label = { Text(tr(R.string.all_boxes)) })
            FilterChip(filters.fragile, { vm.premiumAction { vm.filter.value = filters.copy(fragile = !filters.fragile) } }, label = { Text(tr(R.string.fragile)) })
            FilterChip(filters.openFirst, { vm.premiumAction { vm.filter.value = filters.copy(openFirst = !filters.openFirst) } }, label = { Text(tr(R.string.open_first)) })
            FilterChip(filters.outstanding, { vm.premiumAction { vm.filter.value = filters.copy(outstanding = !filters.outstanding) } }, label = { Text(tr(R.string.outstanding)) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ vm.premiumAction { advanced = !advanced } }) { Icon(Icons.Outlined.Tune, null); Text(tr(R.string.filters)) }
            if(query.isNotBlank()) IconButton({ vm.rememberSearch(true) }) { Icon(Icons.Outlined.BookmarkAdd, tr(R.string.save_search)) }
            IconButton(labels, enabled = data.boxes.any { it.projectId == project.id }) { Icon(Icons.Outlined.Print, tr(R.string.labels)) }
            IconButton(newBox) { Icon(Icons.Outlined.AddBox, tr(R.string.new_box)) }
        }
        if(advanced) Panel {
            Choice(tr(R.string.room_filter), filters.room, listOf("" to tr(R.string.any)) + data.boxes.filter { it.projectId == project.id }.map { it.destination }.filter { it.isNotBlank() }.distinct().map { it to it }) { vm.filter.value = filters.copy(room = it) }
            Choice(tr(R.string.status_filter), filters.status, listOf("" to tr(R.string.any)) + BoxStatus.entries.map { it.name to statusText(it.name) }) { vm.filter.value = filters.copy(status = it) }
            Row { TextButton({ vm.saveFilter() }) { Text(tr(R.string.save_filter)) }; TextButton({ vm.loadFilter() }) { Text(tr(R.string.load_filter)) } }
        }
        if(query.isBlank() && settings.saved.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.saved.forEach { s -> SuggestionChip({ vm.query.value = s }, label = { Text(s, maxLines = 1) }, icon = { Icon(Icons.Outlined.BookmarkBorder, null, Modifier.size(16.dp)) }) }
        }
        if(query.isBlank() && settings.recent.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.recent.take(3).forEach { s -> SuggestionChip({ vm.query.value = s }, label = { Text(s, maxLines = 1) }, icon = { Icon(Icons.Outlined.History, null, Modifier.size(16.dp)) }) }
        }
        Text(tr(R.string.sort_relevance), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelSmall)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if(hits.isEmpty()) item { Panel {
                Text(tr(if(data.boxes.none { it.projectId == project.id }) R.string.empty_boxes else R.string.no_matches), style = MaterialTheme.typography.titleLarge)
                Text(tr(if(data.boxes.none { it.projectId == project.id }) R.string.empty_boxes_body else R.string.no_matches_body))
                Button(newBox) { Text(tr(R.string.new_box)) }
            } }
            items(hits, key = { it.box.id }) { hit -> BoxCard(hit.box, hit.items) { vm.rememberSearch(); vm.openedBox.value = hit.box.id } }
        }
    }
}

@Composable fun BoxCard(box: Box, items: List<Item>, click: () -> Unit) {
    val numbers=NumberFormat.getIntegerInstance(appLocale())
    Surface(onClick = click, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) { Icon(Icons.Outlined.Inventory2, null, Modifier.padding(12.dp).size(24.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(box.code, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(box.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${box.destination.ifBlank { tr(R.string.room_unknown) }} · ${statusText(box.status)}", style = MaterialTheme.typography.bodySmall)
                Text("${tr(R.string.last_location)}: ${box.location.ifBlank { tr(R.string.recorded_location_unknown) }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if(items.isNotEmpty()) Text(items.take(3).joinToString(" · ") { "${numbers.format(it.quantity)} × ${it.name}" }, style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(box.fragile) Text(tr(R.string.fragile), style = MaterialTheme.typography.labelSmall)
                    if(box.heavy) Text(tr(R.string.heavy), style = MaterialTheme.typography.labelSmall)
                    if(box.openFirst) Text(tr(R.string.open_first), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp))
        }
    }
}

@Composable private fun BoxDetail(box: Box, data: Snapshot, vm: AppViewModel, activity: MainActivity, onBack: () -> Unit, onLabels: () -> Unit) {
    var edit by remember { mutableStateOf(false) }; var newItem by remember { mutableStateOf(false) }; var editingItem by remember { mutableStateOf<Item?>(null) }
    var transferItem by remember { mutableStateOf<Item?>(null) }; var deleteItem by remember { mutableStateOf<Item?>(null) }
    var changeStatus by remember { mutableStateOf(false) }; var delete by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<Any?>(null) }; var merge by remember { mutableStateOf<Item?>(null) }; var unbox by remember { mutableStateOf<Item?>(null) }; var unpackAll by remember { mutableStateOf(false) }
    var unpack by remember { mutableStateOf<Item?>(null) }; var storage by remember { mutableStateOf(false) }; var attachment by remember { mutableStateOf<Attachment?>(null) }
    val contents = data.items.filter { it.boxId == box.id }; val settings by vm.settings.collectAsStateWithLifecycle()
    val privateCopy = labelCopy(); val preview = remember(box, privateCopy) { LabelRenderer.labelBitmap(LabelRecord(box), LabelLayout(), LabelOptions(), privateCopy, 100) }
    DisposableEffect(preview) { onDispose { preview.recycle() } }
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row { TextButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null); Text(tr(R.string.back)) }; Spacer(Modifier.weight(1f)); IconButton({ edit = true }) { Icon(Icons.Outlined.Edit, tr(R.string.edit)) } } }
        item { PageTitle(box.name, box.code) }
        item { Panel {
            Text(statusText(box.status), style = MaterialTheme.typography.titleLarge)
            data.planning.boxPlans.find { it.boxId==box.id }?.let { plan->
                Text(optionLabel(plan.priority))
                if(plan.size.isNotBlank()) Text(plan.size)
                if(listOf(plan.length,plan.width,plan.height).any { it.isNotBlank() }) Text(listOf(plan.length,plan.width,plan.height).map { NumberInput.display(it,appLocale()) }.joinToString(" × ")+" "+optionLabel(plan.lengthUnit))
                if(plan.weight.isNotBlank()) Text(NumberInput.display(plan.weight,appLocale())+" "+optionLabel(plan.weightUnit))
                if(plan.packingDate.isNotBlank()) Text(plan.packingDate)
                data.operations.members.find { it.id==plan.memberId }?.let { Text(it.name) }
            }
            Text("${tr(R.string.destination)}: ${box.destination.ifBlank { tr(R.string.room_unknown) }}")
            Text("${tr(R.string.last_location)}: ${box.location.ifBlank { tr(R.string.recorded_location_unknown) }}")
            Text(tr(R.string.offline_search_note), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ changeStatus = true }) { Text(tr(R.string.status_change)) }
                OutlinedButton(onLabels) { Icon(Icons.Outlined.Print, null); Text(tr(R.string.labels)) }
                OutlinedButton({ storage=true }) { Text(tr(R.string.store_box)) }; OutlinedButton({ plan=data.planning.boxPlans.find { it.boxId==box.id } ?: BoxPlan(box.id) }) { Text(tr(R.string.edit_details)) }; OutlinedButton({ unpackAll=true }) { Text(tr(R.string.unpack_box)) }
            }
            if(settings.spoken) { val spokenText = "${box.code}. ${box.name}. ${statusText(box.status)}. ${box.location}. " + contents.joinToString { "${it.quantity} ${it.name}" }
                TextButton({ activity.speak(spokenText) }) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, null); Text(tr(R.string.read_aloud)) }
            }
        } }
        item { Panel {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(R.string.contents), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); IconButton({ newItem = true }) { Icon(Icons.Outlined.Add, tr(R.string.new_item)) } }
            if(contents.isEmpty()) Text(tr(R.string.no_contents))
            contents.forEach { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { editingItem = item }.padding(vertical = 10.dp)) {
                        Text("${NumberFormat.getIntegerInstance(appLocale()).format(item.quantity)} × ${item.name}", style = MaterialTheme.typography.titleMedium)
                        if(item.tags.isNotBlank()) Text(item.tags, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton({ transferItem = item }) { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, tr(R.string.transfer)) }
                    IconButton({ deleteItem = item }) { Icon(Icons.Outlined.DeleteOutline, tr(R.string.delete)) }
                }
                val unpacked=data.operations.itemOptions.find { it.itemId==item.id }?.unpacked ?: 0
                TextButton({ unpack=item }) { Text("${tr(R.string.unpacked_quantity)}: $unpacked / ${item.quantity}") }
                data.planning.itemPlans.find { it.itemId==item.id && it.unit.isNotBlank() }?.let { Text(it.unit) }
                data.planning.attachmentPlans.filter { it.itemId==item.id }.forEach { link->data.operations.attachments.find { it.id==link.attachmentId }?.let { a->TextButton({ attachment=a }) { Text(a.name) } } }
                FlowRow { TextButton({ plan=data.planning.itemPlans.find { it.itemId==item.id } ?: ItemPlan(item.id) }) { Text(tr(R.string.plan_unit)) }; TextButton({ merge=item }) { Text(tr(R.string.merge_items)) }; TextButton({ unbox=item }) { Text(tr(R.string.unbox_item)) } }
                HorizontalDivider()
            }
            OutlinedButton({ newItem = true }) { Text(tr(R.string.new_item)) }
        } }
        item { Panel { Text(tr(R.string.preview), style = MaterialTheme.typography.titleLarge)
            Image(preview.asImageBitmap(), tr(R.string.preview), Modifier.fillMaxWidth().heightIn(max = 340.dp))
            Text(tr(R.string.privacy_label), style = MaterialTheme.typography.bodySmall)
        } }
        item { Panel { Text(tr(R.string.attachments),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.attachment_note))
            data.operations.attachments.filter { it.boxId==box.id }.forEach { a->TextButton({ attachment=a }) { Text(a.name) } }
            OutlinedButton({ activity.importAttachment(box.projectId,box.id) }) { Text(tr(R.string.add_attachment)) }; OutlinedButton({ activity.takePhoto(box.projectId,box.id) }) { Text(tr(R.string.camera_photo)) }; OutlinedButton({ activity.importPhoto(box.projectId,box.id) }) { Text(tr(R.string.gallery_photo)) }
        } }
        item { Panel { Text(tr(R.string.history), style = MaterialTheme.typography.titleLarge)
            val events = data.movements.filter { it.boxId == box.id }
            if(events.isEmpty()) Text(tr(R.string.no_history))
            events.take(30).forEach { m -> Text("${statusText(m.newStatus)} · ${m.location}\n${java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, appLocale()).format(java.util.Date(m.timestamp))}") }
            data.transfers.filter { it.fromBoxId == box.id || it.toBoxId == box.id }.take(20).forEach { t ->
                Text("${t.quantity} × ${t.itemName} · ${data.boxes.find { it.id == t.fromBoxId }?.code ?: "—"} → ${data.boxes.find { it.id == t.toBoxId }?.code ?: "—"}") }
        } }
        item { FlowRow { TextButton({ vm.run { vm.repository.duplicateBox(box.id) } }) { Text(tr(R.string.copy_structure)) }
            TextButton({ delete = true }) { Text(tr(R.string.delete), color = MaterialTheme.colorScheme.error) } } }
    }
    plan?.let { value->PlanEditor(value,data,data.projects.first { it.id==box.projectId },vm) { plan=null } }
    if(unpackAll) Confirm(tr(R.string.unpack_box),tr(R.string.unpack_box_note),{ unpackAll=false }) { vm.run { vm.repository.markBoxUnpacked(box.id) }; unpackAll=false }
    merge?.let { source->
        var target by remember(source.id) { mutableStateOf("") }; val candidates=contents.filter { compatibleItems(data,source,it) }
        FormDialog(tr(R.string.merge_items),{ merge=null },{ vm.run { vm.repository.mergeItems(source.id,target) }; merge=null },valid=candidates.any { it.id==target }) { Text(tr(R.string.merge_note)); if(candidates.isEmpty()) Text(tr(R.string.empty_merge)) else Choice(tr(R.string.contents),target,candidates.map { it.id to "${it.name} · ${it.quantity}" }) { target=it } }
    }
    unbox?.let { item->var quantity by remember(item.id) { mutableStateOf(item.quantity.toString()) }; FormDialog(tr(R.string.unbox_item),{ unbox=null },{ vm.run { vm.repository.unboxItem(item.id,quantity.toInt()) }; unbox=null },valid=quantity.toIntOrNull() in 1..item.quantity) { Text(tr(R.string.unbox_note)); Text(tr(R.string.unbox_metadata_note)); Field(tr(R.string.quantity),quantity,{ quantity=it },true) } }
    if(edit) BoxForm(box, { edit = false }) { name, _, source, destination, fragile, heavy, first, notes ->
        vm.run { vm.repository.saveBox(box.copy(name = name, sourceRoom = source, destination = destination, fragile = fragile, heavy = heavy, openFirst = first, notes = notes)) }; edit = false
    }
    if(newItem || editingItem != null) ItemForm(editingItem, { newItem = false; editingItem = null }) { name, quantity, category, tags, description ->
        val item = (editingItem ?: Item(boxId = box.id, name = name)).copy(name = name, quantity = quantity, category = category, tags = tags, description = description)
        vm.run { vm.repository.saveItem(item) }; newItem = false; editingItem = null
    }
    if(changeStatus) StatusForm(box, { changeStatus = false }) { s, location, correction -> vm.run { vm.repository.saveBox(box.copy(status = s, location = location), correction = correction) }; changeStatus = false }
    unpack?.let { item->
        val options=data.operations.itemOptions.find { it.itemId==item.id } ?: ItemOptions(item.id,currency=data.projects.find { it.id==box.projectId }?.currency ?: "GBP")
        var quantity by remember(item.id) { mutableStateOf(options.unpacked.toString()) }
        var value by remember(item.id) { mutableStateOf(options.value) }; var currency by remember(item.id) { mutableStateOf(options.currency) }
        var condition by remember(item.id) { mutableStateOf(options.condition) }; var fragile by remember(item.id) { mutableStateOf(options.fragile) }; var priority by remember(item.id) { mutableStateOf(options.priority) }
        FormDialog(tr(R.string.unpack_item),{ unpack=null },{
            vm.run { vm.repository.database.withTransaction { vm.repository.markUnpacked(item,quantity.toInt()); vm.repository.saveItemOptions(options.copy(unpacked=quantity.toInt(),value=value,currency=currency,condition=condition,fragile=fragile,priority=priority)) } }; unpack=null
        },valid=quantity.toIntOrNull() in 0..item.quantity && runCatching { if(value.isNotBlank()) Money.parse(value,currency); java.util.Currency.getInstance(currency) }.isSuccess) {
            Text(item.name); Field(tr(R.string.unpacked_quantity),quantity,{ quantity=it },true); Field(tr(R.string.item_value),value,{ value=it },true); Field(tr(R.string.currency),currency,{ currency=it.uppercase(java.util.Locale.ROOT) })
            Field(tr(R.string.item_condition),condition,{ condition=it }); Toggle(tr(R.string.fragile),fragile,{ fragile=it }); Toggle(tr(R.string.open_first),priority,{ priority=it })
        }
    }
    if(storage) {
        val places=data.operations.storage.filter { it.projectId==box.projectId && !it.archived }
        var selected by remember { mutableStateOf(places.firstOrNull()?.id ?: "") }
        FormDialog(tr(R.string.store_box),{ storage=false },{ vm.run { vm.repository.placeInStorage(box,selected) }; storage=false },valid=places.any { it.id==selected }) {
            Text(tr(R.string.storage_confirm)); if(places.isEmpty()) Text(tr(R.string.operations_empty)) else Choice(tr(R.string.storage_places),selected,places.map { it.id to it.label }) { selected=it }
        }
    }
    attachment?.let { a->Confirm(tr(R.string.open_attachment),tr(R.string.open_attachment_note),{ attachment=null }) { activity.openAttachment(a); attachment=null } }
    if(delete) Confirm(tr(R.string.delete), tr(R.string.confirm_delete), { delete = false }) { vm.run { vm.repository.deleteBox(box); vm.openedBox.value = null }; delete = false }
    deleteItem?.let { item -> Confirm(tr(R.string.delete), tr(R.string.confirm_delete), { deleteItem = null }) { vm.run { vm.repository.deleteItem(item) }; deleteItem = null } }
    transferItem?.let { item -> TransferForm(item, data.boxes.filter { it.projectId == box.projectId && it.id != box.id }, { transferItem = null }) { target, n ->
        vm.run { vm.repository.transfer(item.id, target, n) }; transferItem = null
    } }
}

@Composable fun Choice(label: String, selected: String, values: List<Pair<String,String>>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box { OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) { Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall); Text(values.find { it.first == selected }?.second ?: selected) }; Icon(Icons.Outlined.ExpandMore, null) }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 340.dp)) { values.forEach { (key,text) -> DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(key); expanded = false }) } }
    }
}

@Composable fun Field(label: String, value: String, change: (String) -> Unit, numeric: Boolean = false, password: Boolean = false) {
    val locale=appLocale()
    val dateOrTime=!password && (label.contains("YYYY-MM-DD") || label.contains("HH:mm"))
    OutlinedTextField(if(numeric || dateOrTime) NumberInput.display(value,locale) else value, { change((if(numeric) NumberInput.canonical(it,locale) else if(dateOrTime) NumberInput.asciiDigits(it) else it).take(500)) }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if(password) KeyboardType.Password else if(numeric) KeyboardType.Decimal else KeyboardType.Text),
        visualTransformation = if(password) PasswordVisualTransformation() else VisualTransformation.None)
}

@Composable fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value, onValueChange = change).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(value, null)
    }
}

@Composable fun FormDialog(title: String, dismiss: () -> Unit, save: () -> Unit, button: String = tr(R.string.save), valid: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(submitted) { if(submitted) { kotlinx.coroutines.delay(500); submitted=false } }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth(.94f).fillMaxHeight(.90f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(22.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(dismiss) { Text(tr(R.string.cancel)) }; Button({ if(!submitted) { submitted=true; save() } }, enabled = valid && !submitted) { Text(button) } }
            }
        }
    }
}

@Composable fun Notice(title: String, message: String, dismiss: () -> Unit) = AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) }, confirmButton = { TextButton(dismiss) { Text(tr(R.string.close)) } })

@Composable fun Confirm(title: String, message: String, dismiss: () -> Unit, proceed: () -> Unit) {
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(submitted) { if(submitted) { kotlinx.coroutines.delay(500); submitted=false } }
    AlertDialog(onDismissRequest = dismiss,title = { Text(title) }, text = { Text(message) }, dismissButton = { TextButton(dismiss) { Text(tr(R.string.cancel)) } }, confirmButton = { Button({ if(!submitted) { submitted=true; proceed() } },enabled=!submitted) { Text(tr(R.string.proceed)) } })
}
