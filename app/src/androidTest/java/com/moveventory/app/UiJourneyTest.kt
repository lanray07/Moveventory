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
    private lateinit var previousReminderMarks:Map<String,*>
    @Before fun setup() {
        vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        premiumFeatureFixture(vm)
        runBlocking {
            previousPreferences = rule.activity.preferences.data.first()
            previousReminderMarks=rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).all.toMap()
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
            if(::previousReminderMarks.isInitialized) rule.activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).edit().clear().also { edit->previousReminderMarks.forEach { (key,value)->when(value) { is String->edit.putString(key,value); is Long->edit.putLong(key,value); is Int->edit.putInt(key,value); is Boolean->edit.putBoolean(key,value); is Float->edit.putFloat(key,value); is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet()) } } }.commit()
            if(capturedPrevious) vm.repository.restore(previous)
        }
        if(::vm.isInitialized) vm.openedBox.value=null
    }
    private fun capture(name:String,activeDialog:Boolean=false) {
        rule.waitForIdle()
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        // Window focus detects system overlays without relying on stale accessibility roots
        // observed after locale changes on Fire OS.
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        rule.waitUntil(10000) {
            if(activeDialog) automation.rootInActiveWindow?.packageName?.toString()==context.packageName
            else rule.activity.window.decorView.hasWindowFocus()
        }
        // Compose idleness can precede SurfaceFlinger presenting the new screen on Fire.
        automation.waitForIdle(200,2000)
        val folder=File(context.getExternalFilesDir(null),"screenshots").apply { mkdirs() }
        automation.takeScreenshot()?.let { image ->
            try {
                File(folder,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                if(name.contains("-worldwide-")) {
                    val locale=name.substringBefore("-worldwide-"); val scene=name.substringAfter("-worldwide-")
                    val index=listOf("dashboard","finder","contents","label-preview","rooms","tasks","trips","budget","quotes").indexOf(scene)
                    val headlines=InstrumentationRegistry.getInstrumentation().context.assets.open("store-headlines.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject }
                    val headline=headlines[locale].asJsonArray[index].asString
                    val crop=StoreScreenshotRenderer.contentBounds(image.width,image.height,rule.activity.window.decorView.rootWindowInsets)
                    StoreScreenshotRenderer.render(image,headline,File(context.getExternalFilesDir(null),"premium-screenshots/$locale-$scene.png"),rightToLeft=locale=="ar",crop=crop)
                }
            } finally { image.recycle() }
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
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("1 × Coffee machine"))
        rule.onNodeWithText("1 × Coffee machine").assertExists()
        capture("03-box-contents")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Print studio"))
        rule.onNodeWithText("Print studio").performClick()
        rule.onNodeWithText("Private by design: QR codes contain only a random box ID. Contents are excluded unless you choose to include them.").assertExists()
        capture("04-print-studio")
        if(rule.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size == 1) rule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        rule.waitUntil(10000) { rule.onAllNodesWithContentDescription("Label preview").fetchSemanticsNodes().isNotEmpty() }
        capture("05-label-preview")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("1 × Coffee machine"))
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
    @Test fun householdAssignmentFormSavesMultipleRooms() {
        val member=HouseholdMember(projectId=fixtureProjectId,name="Alex")
        runBlocking { vm.repository.database.operations().member(member) }
        rule.waitUntil(10000) { vm.snapshot.value.operations.members.any { it.id==member.id } }
        rule.onNodeWithText("More").performClick()
        rule.onNode(hasText("Moving operations") and hasClickAction()).performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.shipments)) and hasClickAction()).performClick()
        rule.onNodeWithText(rule.activity.getString(R.string.household)).performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.assigned_rooms)) and hasClickAction()).performClick()
        rule.onNode(hasText("New kitchen") and isToggleable()).performClick()
        rule.onNode(hasText("Living room") and isToggleable()).performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.save)) and hasClickAction()).performClick()
        rule.waitUntil(10000) { assignedRoomIds(vm.snapshot.value,member.id).size==2 }
        org.junit.Assert.assertEquals(setOf("New kitchen","Living room"),vm.snapshot.value.rooms.filter { it.id in assignedRoomIds(vm.snapshot.value,member.id) }.map { it.name }.toSet())
        capture("16-household-room-assignments")
    }
    @Test fun unpackingOverviewCompletesOnlyTheConfirmedBox() {
        rule.onNodeWithText("More").performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.unpacking_dashboard)) and hasClickAction()).performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(rule.activity.getString(R.string.unpack_box)))
        capture("17-unpacking-overview")
        rule.onNode(hasText(rule.activity.getString(R.string.unpack_box)) and hasClickAction()).performClick()
        rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.boxes.first { it.code=="KIT-007" }.status=="UNPACKED" && !vm.busy.value }
        val s=vm.snapshot.value;org.junit.Assert.assertEquals(2L,unpackingOverview(s,fixtureProjectId).remaining)
        org.junit.Assert.assertEquals("PACKED",s.boxes.first { it.code=="LIV-003" }.status)
        org.junit.Assert.assertEquals(1,unpackingOverview(s,fixtureProjectId).completedRooms)
    }
    @Test fun localSupplyTemplatePreservesLinesAndAddsOnlyReviewedTasks() {
        org.junit.Assert.assertEquals(6,rule.activity.getString(R.string.supplies_template).lines().size)
        rule.onNodeWithText("More").performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(rule.activity.getString(R.string.local_tools)))
        rule.onNode(hasText(rule.activity.getString(R.string.local_tools)) and hasClickAction()).performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(rule.activity.getString(R.string.supply_checklist)))
        rule.onNode(hasText(rule.activity.getString(R.string.supply_checklist)) and hasClickAction()).performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Packing tape\nMoving boxes")
        rule.onNode(hasText(rule.activity.getString(R.string.add_selected_tasks)) and hasClickAction()).performClick()
        rule.waitUntil(10000) { vm.snapshot.value.tasks.any { it.title=="Packing tape" } && vm.snapshot.value.tasks.any { it.title=="Moving boxes" } && !vm.busy.value }
        org.junit.Assert.assertEquals(4,vm.snapshot.value.tasks.size)
    }
    @Test fun storedLooseSearchAndRetrievalUseActualForms() {
        val place=StoragePlace(projectId=fixtureProjectId,label="QA Unit"); val loose=LooseItem(projectId=fixtureProjectId,name="Studio chair")
        runBlocking { vm.repository.saveStorage(place);vm.repository.database.operations().loose(loose);vm.repository.storeLoose(loose.id,place.id) }
        rule.waitUntil(10000) { vm.snapshot.value.planning.loosePlacements.any { it.looseId==loose.id } }
        rule.onNodeWithText("More").performClick();rule.onNode(hasText("Moving operations") and hasClickAction()).performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.shipments)) and hasClickAction()).performClick();rule.onNodeWithText(rule.activity.getString(R.string.storage_places)).performClick()
        rule.onNode(hasText(rule.activity.getString(R.string.storage_inventory)) and hasClickAction()).performClick()
        val field=hasSetTextAction() and hasText(rule.activity.getString(R.string.finder_hint))
        rule.onNode(field).performTextInput("no such belonging");rule.onNodeWithText(rule.activity.getString(R.string.no_matches)).assertExists()
        rule.onNode(field).performTextReplacement("studio")
        val list=hasScrollToIndexAction() and hasAnyDescendant(hasText(rule.activity.getString(R.string.loose_storage_note)))
        rule.onNode(list).performScrollToNode(hasText(rule.activity.getString(R.string.record_retrieval)))
        rule.onNode(hasText(rule.activity.getString(R.string.record_retrieval)) and hasClickAction()).performClick()
        rule.onNode(hasSetTextAction() and hasText(rule.activity.getString(R.string.destination))).performTextReplacement("New studio")
        rule.onNode(hasText(rule.activity.getString(R.string.save)) and hasClickAction()).performClick()
        rule.waitUntil(10000) { vm.snapshot.value.planning.loosePlacements.any { it.looseId==loose.id && it.retrievedAt!=null } && vm.snapshot.value.operations.loose.any { it.id==loose.id && it.destination=="New studio" } }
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
        rule.onAllNodes(isToggleable())[0].performScrollTo().performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.size==1 }
        rule.onNodeWithText("Record loading").performScrollTo().performClick(); rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.single().loadedAt!=null }
        rule.onNodeWithText("Record delivery").performScrollTo().performClick(); rule.onNodeWithText("Continue").performClick()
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
    @Test fun parsedAddCommandStaysEditableAndRequiresSave() {
        val command="Add 3 Fixture command lantern"
        reviewTypedCommand(command)
        rule.onNode(hasSetTextAction() and hasText("Fixture command lantern")).assertExists()
        rule.onNode(hasSetTextAction() and hasText("3")).assertExists()
        org.junit.Assert.assertFalse(vm.snapshot.value.items.any { it.name=="Fixture command lantern" })
        capture("18-local-command-review",activeDialog=true)
        rule.onNodeWithText("Cancel").performClick()
        org.junit.Assert.assertFalse(vm.snapshot.value.items.any { it.name=="Fixture command lantern" })
        rule.onNode(hasText(rule.activity.getString(R.string.review_command)) and hasClickAction() and !hasSetTextAction()).performClick()
        rule.onNodeWithText("Save").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.items.any { it.name=="Fixture command lantern" && it.quantity==3 } }
    }
    @Test fun parsedStatusCommandSelectsOnlyTheNamedBoxAndWaitsForConfirmation() {
        val box=vm.snapshot.value.boxes.first { it.projectId==fixtureProjectId && it.code=="LIV-003" }
        reviewTypedCommand("Mark LIV-003 Delivered")
        rule.waitForIdle()
        org.junit.Assert.assertEquals("PACKED",vm.snapshot.value.boxes.first { it.id==box.id }.status)
        capture("19-local-status-review",activeDialog=true)
        rule.onNodeWithText("Save").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.boxes.first { it.id==box.id }.status=="DELIVERED" }
        org.junit.Assert.assertFalse(vm.snapshot.value.movements.any { it.boxId!=box.id && it.newStatus=="DELIVERED" })
    }
    private fun reviewTypedCommand(command:String) {
        rule.onNodeWithText("More").performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(rule.activity.getString(R.string.local_tools)))
        rule.onNode(hasText(rule.activity.getString(R.string.local_tools)) and hasClickAction()).performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasSetTextAction())
        rule.onNode(hasSetTextAction()).performTextReplacement(command)
        val review=hasText(rule.activity.getString(R.string.review_command)) and hasClickAction() and !hasSetTextAction()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(review)
        rule.onNode(review).performClick()
    }
    @Test fun reviewedVoiceTextAddsOnlyTheConfirmedBelonging() {
        rule.runOnUiThread { rule.activity.transcript="Fixture spoken lantern" }
        rule.onNode(hasText("Action after review") and hasClickAction()).performClick()
        rule.onNodeWithText(rule.activity.getString(R.string.new_item)).performClick()
        rule.onNodeWithText("Save").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.items.any { it.name=="Fixture spoken lantern" } }
        org.junit.Assert.assertEquals(1,vm.snapshot.value.items.count { it.name=="Fixture spoken lantern" })
    }
    @Test fun checklistTemplatesAreReviewableAndDoNotDuplicateExistingTasks() {
        rule.onNodeWithText("Tasks").performClick(); rule.onNodeWithText("Moving checklist templates").performClick()
        rule.onNodeWithText("Add selected tasks").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.tasks.size==18 }
        rule.onNodeWithText("Moving checklist templates").performClick(); rule.onNodeWithText("Add selected tasks").performClick()
        rule.waitUntil(10000) { !vm.busy.value }; org.junit.Assert.assertEquals(18,vm.snapshot.value.tasks.size)
        org.junit.Assert.assertTrue(vm.snapshot.value.operations.taskOptions.any { it.relativeDays==-7 })
    }
    @Test fun projectStructureCanBeDuplicatedAndDeletedWithoutTouchingOriginal() {
        rule.onNodeWithText("More").performClick(); rule.onNodeWithText("Duplicate project structure").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Fixture second move"); rule.onNodeWithText("Save").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.projects.size==2 && vm.project.value?.name=="Fixture second move" }
        val duplicate=vm.project.value!!; org.junit.Assert.assertTrue(vm.snapshot.value.items.none { item->vm.snapshot.value.boxes.any { it.projectId==duplicate.id && it.id==item.boxId } })
        rule.onNodeWithText("Delete this project").performScrollTo().performClick(); rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10000) { vm.snapshot.value.projects.size==1 && !vm.busy.value }
        org.junit.Assert.assertEquals(fixtureProjectId,vm.snapshot.value.projects.single().id); org.junit.Assert.assertEquals(4,vm.snapshot.value.items.size)
    }
    @Test fun quietHoursCanBeChangedThroughSettings() {
        rule.onNodeWithText("More").performClick(); rule.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
        rule.onNodeWithText("Quiet hours").performScrollTo().performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("13:00"); rule.onAllNodes(hasSetTextAction())[1].performTextReplacement("15:30")
        rule.onNodeWithText("Save").performClick(); rule.waitUntil(10000) { vm.settings.value.quietStart=="13:00" && vm.settings.value.quietEnd=="15:30" }
    }
    @Test fun manualTripCodeRequiresConfirmationAndRejectsUnassignedBoxes() {
        val ids=runBlocking { val p=vm.repository.snapshot().projects.single(); val b=vm.repository.snapshot().boxes.first { it.code=="KIT-007" }; val trip=Shipment(projectId=p.id,label="Code review"); vm.repository.database.operations().shipment(trip); vm.repository.assign(trip.id,b.id); trip.id to b.id }
        rule.runOnUiThread { rule.activity.reviewTripCode(ids.first,"KIT-007") }
        rule.waitUntil(10000) { rule.activity.tripScanReview!=null }
        org.junit.Assert.assertNull(runBlocking { vm.repository.snapshot() }.operations.shipmentBoxes.single().loadedAt)
        rule.onNodeWithText("Continue").performClick(); rule.waitUntil(10000) { vm.snapshot.value.operations.shipmentBoxes.single().loadedAt!=null }
        rule.runOnUiThread { rule.activity.reviewTripCode(ids.first,"LIV-003") }; rule.waitUntil(10000) { vm.scanIssue.value }
        org.junit.Assert.assertEquals(1,vm.snapshot.value.operations.shipmentBoxes.size)
    }
    @Test fun roomPlanningDetailsPersistFromTheActualForm() {
        rule.onNodeWithText("Rooms").performClick()
        rule.onAllNodesWithText("Edit planning details")[0].performClick()
        rule.onNode(hasSetTextAction() and hasText(rule.activity.getString(R.string.plan_plannedBoxes))).performTextInput("6")
        rule.onNode(hasSetTextAction() and hasText(rule.activity.getString(R.string.plan_notes))).performTextInput("Fictional room note")
        rule.onNode(hasSetTextAction() and hasText(rule.activity.getString(R.string.plan_checklist))).performTextInput("Check supplies\nPack shelves")
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        rule.waitUntil(10000) { vm.snapshot.value.planning.roomPlans.any { it.plannedBoxes=="6" && it.notes=="Fictional room note" } }
    }
    @Test fun reminderPostsGenericPrivateNotificationAndSnoozes() {
        val activity=rule.activity
        val manager=activity.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        org.junit.Assume.assumeTrue(manager.areNotificationsEnabled())
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT<33 || activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
        val reminderId=runBlocking {
            activity.preferences.edit { it[stringPreferencesKey("quiet_start")]="00:00"; it[stringPreferencesKey("quiet_end")]="00:00" }
            activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).edit().clear().commit()
            val task=MovingTask(projectId=fixtureProjectId,title="PRIVATE_HOUSEHOLD_TASK",dueDate=java.time.LocalDate.now().minusDays(1).toString())
            vm.repository.dao.task(task); vm.repository.database.operations().taskOption(TaskOptions(task.id,reminder=true))
            task.id
        }
        val request=androidx.work.OneTimeWorkRequestBuilder<TaskReminderWorker>().build()
        androidx.work.WorkManager.getInstance(activity).enqueue(request)
        rule.waitUntil(30000) { manager.activeNotifications.any { it.id==1701 } }
        val notification=manager.activeNotifications.single { it.id==1701 }.notification
        org.junit.Assert.assertEquals(android.app.Notification.VISIBILITY_PRIVATE,notification.visibility)
        org.junit.Assert.assertEquals(activity.getString(R.string.reminder_body),notification.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString())
        org.junit.Assert.assertFalse(notification.extras.toString().contains("PRIVATE_HOUSEHOLD_TASK"))
        notification.actions.single().actionIntent.send()
        rule.waitUntil(10000) { activity.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).getLong("snoozeUntil",0)>System.currentTimeMillis() && manager.activeNotifications.none { it.id==1701 } }
        File(activity.getExternalFilesDir(null),"validation/reminder-delivery.json").writeText("""{"private_copy":"PASS","notification_posted":"PASS","snooze_24h":"PASS","exact_timing_guaranteed":false}""")
        runBlocking { vm.repository.dao.allTasks().find { it.id==reminderId }?.let { vm.repository.dao.task(it.copy(done=true)) } }
        androidx.work.WorkManager.getInstance(activity).cancelWorkById(request.id)
    }
    @Test fun replacementRevokesEarlierDocumentViewerGrant()=runBlocking {
        val b=vm.repository.snapshot().boxes.first()
        val saved=vm.repository.addAttachment(b.projectId,b.id,"Before.pdf","application/pdf","%PDF-1.7 BEFORE".toByteArray())
        val old=AttachmentProvider.uri(rule.activity,saved.id)
        org.junit.Assert.assertTrue(rule.activity.contentResolver.openInputStream(old)!!.use { it.readBytes().isNotEmpty() })
        vm.repository.savePlan(AttachmentPlan(saved.id,notes="Retain metadata")); vm.repository.replaceAttachment(saved.id,"After.pdf","application/pdf","%PDF-1.7 AFTER".toByteArray())
        org.junit.Assert.assertTrue(runCatching { rule.activity.contentResolver.openInputStream(old)!!.close() }.isFailure)
        val current=AttachmentProvider.uri(rule.activity,saved.id)
        org.junit.Assert.assertEquals("%PDF-1.7 AFTER",rule.activity.contentResolver.openInputStream(current)!!.use { String(it.readBytes()) })
        org.junit.Assert.assertEquals("Retain metadata",vm.repository.snapshot().planning.attachmentPlans.single().notes)
    }
    @Test fun worldwideDraftResourcesRenderFinderAndLabels() {
        val fixtures=InstrumentationRegistry.getInstrumentation().context.assets.open("localized-fixtures.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject }
        val requestedLocale = InstrumentationRegistry.getArguments().getString("locale_filter")
        require(requestedLocale == null || requestedLocale in supportedLocales)
        for(locale in supportedLocales.filter { requestedLocale == null || it == requestedLocale }) {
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
                    quotes=listOf(Quote(projectId=project.id,company="MoveCo A",amount="650.00",currency="GBP",services=resources.getString(R.string.plan_loading)),Quote(projectId=project.id,company="MoveCo B",amount="820.00",currency="GBP",services=resources.getString(R.string.plan_materials))),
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
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(4)
            rule.onNodeWithText("MoveCo A",substring=true).assertExists()
            capture("$locale-worldwide-quotes")
            // Exercise long/RTL offer copy in the actual dialog. No product
            // price or purchase availability is fabricated by this fixture.
            rule.runOnUiThread { premiumFeatureFixture(vm, false); vm.showPremium.value = true }
            val quota = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag(locale)).format(20)
            try {
                rule.waitUntil(10000) { rule.onAllNodesWithText(resources.getString(R.string.billing_free, quota)).fetchSemanticsNodes().size == 1 }
                rule.onNodeWithText(resources.getString(R.string.billing_free, quota)).assertExists()
            } catch (failure: Throwable) { capture("$locale-premium-offer-failure", activeDialog = true); throw failure }
            rule.onNodeWithText(resources.getString(R.string.billing_buy)).performScrollTo().assertIsNotEnabled()
            rule.onNodeWithText(resources.getString(R.string.billing_restore)).performScrollTo().assertIsDisplayed()
            capture("$locale-premium-offer", activeDialog = true)
            rule.onNodeWithText(resources.getString(R.string.back)).performClick()
            rule.waitUntil(10000) { !vm.showPremium.value }
            rule.runOnUiThread { premiumFeatureFixture(vm) }
        }
    }
}
