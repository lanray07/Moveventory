package com.moveventory.app

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.core.*
import org.junit.*
import java.io.File

class UiJourneyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: AppViewModel
    private var previous = Snapshot()
    private var capturedPrevious=false
    private var fixtureProjectId=""
    private lateinit var previousPreferences: Preferences
    private lateinit var previousReminderMarks:Map<String,String>
    @Before fun setup() {
        vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        runBlocking {
            previousPreferences = rule.activity.preferences.data.first()
            previousReminderMarks=rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).all.mapNotNull { (key,value)->(value as? String)?.let { key to it } }.toMap()
            rule.activity.preferences.edit {
                it[stringPreferencesKey("locale")] = ""; it[booleanPreferencesKey("dark")] = false; it[booleanPreferencesKey("spoken")]=false
                it.remove(stringPreferencesKey("recent")); it.remove(stringPreferencesKey("saved")); it.remove(stringPreferencesKey("filter"))
            }
            rule.activity.unlocked=true
            previous = vm.repository.exportSnapshot()
            capturedPrevious=true
            val p = Project(name="The next chapter",movingDate="2027-01-16",plannedBoxes=24,budget="1200.00")
            fixtureProjectId=p.id
            val kitchen = Box(projectId=p.id,code="KIT-007",name="Kitchen appliances",sourceRoom="Kitchen",destination="New kitchen",location="Kitchen counter",status="DELIVERED",fragile=true,openFirst=true)
            val living = Box(projectId=p.id,code="LIV-003",name="Living room electronics",sourceRoom="Living room",destination="Living room",status="PACKED",openFirst=true)
            val bedroom = Box(projectId=p.id,code="BED-002",name="Bedding & linens",destination="Main bedroom",status="LOADED")
            val items = listOf(Item(boxId=kitchen.id,name="Coffee machine",quantity=1,tags="morning essentials"), Item(boxId=kitchen.id,name="Mugs",quantity=4),
                Item(boxId=living.id,name="Television remote",quantity=1),Item(boxId=bedroom.id,name="Television remote",quantity=1))
            vm.repository.restore(Snapshot(projects=listOf(p),boxes=listOf(kitchen,living,bedroom),items=items,
                rooms=listOf(RoomRecord(projectId=p.id,name="New kitchen"),RoomRecord(projectId=p.id,name="Living room"),RoomRecord(projectId=p.id,name="Main bedroom")),
                tasks=listOf(MovingTask(projectId=p.id,title="Confirm moving day arrangements"),MovingTask(projectId=p.id,title="Pack an open-first box",done=true))))
            vm.selectedProject.value=p.id; vm.query.value=""; vm.filter.value=FinderFilter(); vm.openedBox.value=null
        }
        rule.waitUntil(15000) { vm.project.value?.id==fixtureProjectId && vm.snapshot.value.projects.singleOrNull()?.id==fixtureProjectId &&
            vm.snapshot.value.boxes.size==3 && vm.snapshot.value.boxes.all { it.projectId==fixtureProjectId } && vm.snapshot.value.items.size==4 &&
            vm.settings.value.locale.isBlank() && vm.settings.value.recent.isEmpty() && vm.settings.value.saved.isEmpty() }
    }
    @After fun restore() {
        runBlocking {
            if(::previousPreferences.isInitialized) rule.activity.preferences.updateData { previousPreferences }
            if(::previousReminderMarks.isInitialized) rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).edit().clear().also { edit->previousReminderMarks.forEach { (key,value)->edit.putString(key,value) } }.commit()
            if(capturedPrevious) vm.repository.restore(previous)
        }
        if(::vm.isInitialized) vm.openedBox.value=null
    }
    private fun capture(name:String) {
        rule.waitForIdle()
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        // Window focus detects system overlays without relying on stale accessibility roots
        // observed after locale changes on Fire OS.
        rule.waitUntil(10000) { rule.activity.window.decorView.hasWindowFocus() }
        // Compose idleness can precede SurfaceFlinger presenting the new screen on Fire.
        automation.waitForIdle(200,2000)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val folder=File(context.getExternalFilesDir(null),"screenshots").apply { mkdirs() }
        automation.takeScreenshot()?.let { image ->
            File(folder,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }; image.recycle()
        }
    }
    @Test fun finderOpensRealInventoryAndLabelPreview() {
        capture("01-command-centre")
        rule.onNodeWithText("Smart Box Finder").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("coffee mach")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitUntil(15000) { vm.results.value.size==1 && vm.results.value.first().box.code=="KIT-007" }
        rule.onNodeWithText("KIT-007").assertIsDisplayed(); rule.onNodeWithText("New kitchen · Delivered").assertIsDisplayed()
        capture("02-smart-box-finder")
        rule.onNodeWithText("Kitchen appliances").performClick()
        rule.onNodeWithText("1 × Coffee machine").assertExists()
        capture("03-box-contents")
        rule.onNodeWithText("Print studio").performClick()
        rule.onNodeWithText("Private by design: QR codes contain only a random box ID. Contents are excluded unless you choose to include them.").assertExists()
        capture("04-print-studio")
        if(rule.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size == 1) rule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        rule.waitUntil(10000) { rule.onAllNodesWithContentDescription("Label preview").fetchSemanticsNodes().isNotEmpty() }
        capture("05-label-preview")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("1 × Coffee machine").assertExists()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Smart Box Finder").assertExists()
    }
    @Test fun duplicateItemsRemainDistinctAndUnknownSearchIsEmpty() {
        rule.onNodeWithText("Smart Box Finder").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("remote")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitUntil(15000) { vm.results.value.size==2 }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.onNodeWithText("BED-002").assertIsDisplayed()
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
        rule.onNodeWithText("LIV-003").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextReplacement("nonexistent belongings")
        rule.waitUntil(15000) { vm.results.value.isEmpty() }
        rule.onNodeWithText("No recorded matches").assertExists()
    }
    @Test fun localizedFinderAndLabelScreensUseActualUi() {
        val locales = listOf(
            listOf("fr-FR","Cartons","Retrouver un carton","Appareils de cuisine","Nouvelle cuisine","Machine à café","cafe","Atelier d’étiquettes","Aperçu de l’étiquette"),
            listOf("es-ES","Cajas","Buscador de cajas","Electrodomésticos de cocina","Nueva cocina","Cafetera","cafe","Estudio de etiquetas","Vista previa de etiqueta"),
            listOf("de-DE","Kartons","Kartonsuche","Küchengeräte","Neue Küche","Kaffeemaschine","kaffee","Etikettenstudio","Etikettenvorschau"),
            listOf("ar","الصناديق","البحث عن الصناديق","أجهزة المطبخ","المطبخ الجديد","ماكينة قهوة","قهوة","استوديو الملصقات","معاينة الملصق"))
        for(values in locales) {
            val locale=values[0]; val nav=values[1]; val finder=values[2]; val name=values[3]
            val destination=values[4]; val itemName=values[5]; val query=values[6]; val studio=values[7]
            runBlocking {
                val snapshot=vm.repository.snapshot(); val b=snapshot.boxes.first { it.code=="KIT-007" }
                vm.repository.saveBox(b.copy(name=name,destination=destination))
                vm.repository.saveItem(snapshot.items.first { it.boxId==b.id && it.quantity==1 }.copy(name=itemName))
                rule.activity.preferences.edit { it[stringPreferencesKey("locale")] = locale }
            }
            rule.waitUntil(10000) { vm.settings.value.locale==locale }
            rule.waitForIdle()
            rule.onNodeWithText(nav).performClick()
            vm.query.value=query
            rule.waitUntil(10000) { vm.results.value.size==1 && vm.results.value.first().box.name==name }
            rule.onNodeWithText(finder).assertIsDisplayed(); capture("$locale-finder")
            rule.onNodeWithText(name).performClick()
            rule.onNodeWithText(studio).performClick()
            if(rule.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size==1) rule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            rule.waitUntil(10000) { rule.onAllNodesWithContentDescription(values[8]).fetchSemanticsNodes().isNotEmpty() }
            capture("$locale-label-preview")
        }
    }
    @Test fun missingSpeechServiceKeepsTypedSearchUsable() {
        org.junit.Assume.assumeFalse(android.speech.SpeechRecognizer.isRecognitionAvailable(rule.activity))
        rule.onNodeWithContentDescription("Voice search").performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Speech is unavailable for this device or language, or permission was denied. You can type your search instead.").assertExists()
        rule.onNodeWithText("Close").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("coffee")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitUntil(10000) { vm.results.value.size==1 }
        rule.onNodeWithText("KIT-007").assertExists()
    }
    @Test fun tripCreationLoadingAndDeliveryUseRealRecords() {
        rule.onNodeWithText("More").performClick()
        rule.onNode(hasText("Moving operations") and hasClickAction()).performClick()
        rule.onNodeWithText("Add record").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("First van trip")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("New home")
        rule.onNodeWithText("Save").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipments.size==1 }
        capture("06-trip-reconciliation")
        rule.onNode(hasText("Expected boxes") and hasClickAction()).performClick()
        rule.onAllNodes(isToggleable())[0].performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.size==1 }
        rule.onNodeWithText("Record loading").performClick(); rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.single().loadedAt!=null }
        rule.onNodeWithText("Record delivery").performClick(); rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.single().deliveredAt!=null }
        rule.onNodeWithTag("trip-close").performClick()
        rule.onNodeWithText("1 expected · 0 not loaded · 0 awaiting delivery · 1 delivered").assertExists()
        capture("07-trip-delivery")
    }
    @Test fun encryptedAttachmentProviderReadsAndRejectsWrites() = runBlocking {
        val box=vm.repository.snapshot().boxes.first()
        val bytes="%PDF-1.7 fictional private document".toByteArray()
        vm.repository.addAttachment(box.projectId,box.id,"Fictional document.pdf","application/pdf",bytes)
        val attachment=vm.repository.snapshot().operations.attachments.single()
        val uri=AttachmentProvider.uri(rule.activity,attachment.id); val resolver=rule.activity.contentResolver
        org.junit.Assert.assertArrayEquals(bytes,resolver.openInputStream(uri)!!.use { it.readBytes() })
        resolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME,android.provider.OpenableColumns.SIZE),null,null,null)!!.use {
            org.junit.Assert.assertTrue(it.moveToFirst()); org.junit.Assert.assertEquals(attachment.name,it.getString(0)); org.junit.Assert.assertEquals(bytes.size,it.getInt(1))
        }
        org.junit.Assert.assertTrue(runCatching { resolver.openOutputStream(uri,"w")!!.use { it.write(0) } }.isFailure)
        vm.repository.deleteAttachment(attachment)
        org.junit.Assert.assertTrue(runCatching { resolver.openInputStream(uri)!!.close() }.isFailure)
    }
    @Test fun movingDateOffsetIsShownInsteadOfAnOverriddenFixedDate() {
        val taskId=runBlocking {
            val task=vm.repository.snapshot().tasks.first()
            vm.repository.dao.task(task.copy(dueDate="2027-01-01"))
            vm.repository.database.operations().taskOption(TaskOptions(task.id,relativeDays=3))
            task.id
        }
        rule.waitUntil(10000) { vm.snapshot.value.operations.taskOptions.any { it.taskId==taskId && it.relativeDays==3 } && vm.snapshot.value.tasks.any { it.id==taskId && it.dueDate=="2027-01-01" } }
        rule.onNodeWithText("Tasks").performClick()
        val formatter=java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(rule.activity.resources.configuration.locales[0])
        rule.onNodeWithText(formatter.format(java.time.LocalDate.of(2027,1,13))).assertExists()
        rule.onNodeWithText(formatter.format(java.time.LocalDate.of(2027,1,1))).assertDoesNotExist()
    }
    @Test fun deletingMovingDataAlsoClearsPrivateSearchAndReminderState() {
        runBlocking { rule.activity.preferences.edit {
            it[stringPreferencesKey("recent")]="Fixture private query"; it[stringPreferencesKey("saved")]="Fixture saved query"; it[stringPreferencesKey("filter")]="Fixture private room"
        } }
        rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).edit().putString("fixture-reminder","2027-01-13").commit()
        vm.query.value="Fixture private query"; vm.filter.value=FinderFilter(room="Fixture private room")
        rule.onNodeWithText("More").performClick(); rule.onNode(hasScrollToIndexAction()).performScrollToIndex(9)
        rule.onNodeWithText(rule.activity.getString(R.string.delete_all)).performClick(); rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.projects.isEmpty() && vm.query.value.isEmpty() && vm.filter.value.room.isEmpty() && !vm.busy.value }
        val preferences=runBlocking { rule.activity.preferences.data.first() }
        listOf("recent","saved","filter").forEach { org.junit.Assert.assertNull(preferences[stringPreferencesKey(it)]) }
        rule.waitUntil(10000) { rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).all.isEmpty() }
    }
    @Test fun deviceCredentialLockHidesInventoryUntilSuccessfulSystemConfirmation() {
        val activity=rule.activity
        val pin=InstrumentationRegistry.getArguments().getString("qa_pin")
        org.junit.Assume.assumeTrue(android.os.Build.HARDWARE=="ranchu" && pin!=null && Regex("[0-9]{4,8}").matches(pin) && rule.activity.lockAvailable())
        try {
            rule.runOnUiThread { activity.setAppLock(true) }
            rule.waitUntil(10000) { vm.settings.value.appLock }
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            rule.onNodeWithText("Your moving records are locked.").assertExists()
            rule.onNodeWithText("Kitchen appliances").assertDoesNotExist()
            rule.onNodeWithText("Unlock Moveventory").performClick()
            val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.serviceInfo=automation.serviceInfo.apply { flags=flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
            rule.waitUntil(10000) {
                automation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId("com.android.systemui:id/lockPassword")?.any { it.isFocused && it.isVisibleToUser && it.isPassword }==true
            }
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("input keyevent 67 67 67 67 67 67 67 67")).use { it.readBytes() }
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("input text $pin")).use { it.readBytes() }
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("input keyevent 66")).use { it.readBytes() }
            rule.waitUntil(15000) { activity.unlocked }
            rule.onNodeWithText("Your moving records are locked.").assertDoesNotExist()
        } finally {
            if(!activity.unlocked) android.os.ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4")).use { it.readBytes() }
            rule.runOnUiThread { activity.setAppLock(false); activity.unlocked=true }
        }
    }
    @Test fun worldwideDraftResourcesRenderFinderAndLabels() {
        val fixtures=InstrumentationRegistry.getInstrumentation().context.assets.open("localized-fixtures.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject }
        for(locale in supportedLocales) {
            val resources=rule.activity.createConfigurationContext(android.content.res.Configuration(rule.activity.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag(locale)) }).resources
            val expected=mapOf("it-IT" to "Scatole","pt-BR" to "Caixas","pt-PT" to "Caixas","nl-NL" to "Dozen","pl-PL" to "Pudła","sv-SE" to "Flyttlådor","ja-JP" to "箱","hi-IN" to "डिब्बे","tr-TR" to "Kutular","id-ID" to "Kardus","ko-KR" to "상자","zh-Hans" to "箱子","zh-Hant" to "箱子")
            expected[locale]?.let { org.junit.Assert.assertEquals("Runtime resource fallback for $locale",it,resources.getString(R.string.boxes)) }
            val fixture=fixtures[if(locale=="zh-Hant") locale else locale.substringBefore('-')].asJsonArray.map { it.asString }
            runBlocking {
                val snapshot=vm.repository.snapshot(); val b=snapshot.boxes.first { it.code=="KIT-007" }
                val project=snapshot.projects.single().copy(name=fixture[4]); val boxes=snapshot.boxes.mapIndexed { i,box->box.copy(name=if(box.id==b.id) fixture[0] else resources.getString(R.string.boxes)+" ${i+1}",sourceRoom=fixture[1],destination=fixture[1],location=if(box.id==b.id) fixture[1] else "") }
                val shipment=Shipment(projectId=project.id,label=resources.getString(R.string.trip_name)+" 1",destination=fixture[1])
                vm.repository.restore(snapshot.copy(projects=listOf(project),boxes=boxes,items=snapshot.items.map { item->item.copy(name=if(item.quantity!=1) fixture[3] else if(item.boxId==b.id) fixture[2] else resources.getString(R.string.contents),tags="") },
                    rooms=snapshot.rooms.mapIndexed { i,room->room.copy(name=if(i==0) fixture[1] else resources.getString(R.string.rooms)+" ${i+1}") },
                    tasks=snapshot.tasks.map { it.copy(title=resources.getString(R.string.plan_task,fixture[1]),dueDate="2027-01-10") },
                    expenses=listOf(Expense(projectId=project.id,title=resources.getString(R.string.storage_places),amount="125.00",currency="GBP")),
                    quotes=listOf(Quote(projectId=project.id,company="MoveCo",amount="650.00",currency="GBP",services=resources.getString(R.string.services))),
                    operations=Operations(shipments=listOf(shipment),shipmentBoxes=boxes.map { ShipmentBox(shipment.id,it.id,loadedAt=if(it.status=="LOADED" || it.status=="DELIVERED") 1L else null,deliveredAt=if(it.status=="DELIVERED") 2L else null) })))
                rule.activity.preferences.edit { it[stringPreferencesKey("locale")]=locale }
                vm.openedBox.value=null; vm.query.value=fixture[2]
            }
            rule.waitUntil(10000) { vm.settings.value.locale==locale }
            rule.waitForIdle()
            rule.onNode(hasText(resources.getString(R.string.dashboard)) and hasClickAction()).performClick()
            capture("$locale-worldwide-dashboard")
            rule.onNodeWithText(resources.getString(R.string.boxes)).performClick()
            rule.waitUntil(15000) { vm.results.value.size==1 }
            rule.onNodeWithText(resources.getString(R.string.finder)).assertExists()
            capture("$locale-worldwide-finder")
            rule.onNodeWithText("KIT-007").performClick()
            capture("$locale-worldwide-contents")
            rule.onNodeWithText(resources.getString(R.string.labels)).performClick()
            if(rule.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size==1) rule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            rule.waitUntil(10000) { rule.onAllNodesWithContentDescription(resources.getString(R.string.preview)).fetchSemanticsNodes().isNotEmpty() }
            capture("$locale-worldwide-label-preview")
            // Leave label studio before switching language; its state is retained by Compose.
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.onNode(hasText(resources.getString(R.string.rooms)) and hasClickAction()).performClick(); capture("$locale-worldwide-rooms")
            rule.onNode(hasText(resources.getString(R.string.tasks)) and hasClickAction()).performClick(); capture("$locale-worldwide-tasks")
            rule.onNode(hasText(resources.getString(R.string.more)) and hasClickAction()).performClick()
            rule.onNode(hasText(resources.getString(R.string.operations)) and hasClickAction()).performClick()
            rule.onAllNodesWithText(resources.getString(R.string.expected_boxes))[0].assertIsDisplayed()
            capture("$locale-worldwide-trips")
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            rule.onNodeWithText(resources.getString(R.string.budget_title)).assertExists(); capture("$locale-worldwide-budget")
        }
    }
}
