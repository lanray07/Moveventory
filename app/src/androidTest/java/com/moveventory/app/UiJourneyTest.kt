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
    private lateinit var previousPreferences: Preferences
    @Before fun setup() {
        vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        runBlocking {
            previousPreferences = rule.activity.preferences.data.first()
            rule.activity.preferences.edit { it[stringPreferencesKey("locale")] = ""; it[booleanPreferencesKey("dark")] = false }
            previous = vm.repository.snapshot()
            val p = Project(name="The next chapter",movingDate="2027-01-16",plannedBoxes=24,budget="1200.00")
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
        rule.waitUntil(15000) { vm.project.value != null && vm.snapshot.value.boxes.size==3 && vm.snapshot.value.items.size==4 }
    }
    @After fun restore() { runBlocking { vm.repository.restore(previous); rule.activity.preferences.updateData { previousPreferences } }; vm.openedBox.value = null }
    private fun capture(name:String) {
        rule.waitForIdle()
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        // Window focus detects system overlays without relying on stale accessibility roots
        // observed after locale changes on Fire OS.
        rule.waitUntil(10000) { rule.activity.window.decorView.hasWindowFocus() }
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
}
