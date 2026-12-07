package com.moveventory.app

import android.app.Application
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moveventory.app.data.*
import com.moveventory.app.domain.SearchText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

val android.content.Context.preferences by preferencesDataStore("settings")
data class FinderFilter(val fragile: Boolean = false, val openFirst: Boolean = false, val outstanding: Boolean = false,
    val room: String = "", val status: String = "")
data class UserSettings(val locale: String = "", val dark: Boolean = false, val spoken: Boolean = false,
    val recent: List<String> = emptyList(), val saved: List<String> = emptyList(),val appLock:Boolean=false,val quietStart:String="22:00",val quietEnd:String="08:00")

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val billing = com.moveventory.app.billing.AmazonBilling(application, viewModelScope)
    val showPremium = MutableStateFlow(false)
    fun premiumAction(action: () -> Unit) { if (billing.isPremium()) action() else showPremium.value = true }
    val repository = InventoryRepository(InventoryDatabase.open(application),AttachmentCipher(application),billing::isPremium)
    private val dao = repository.dao
    val selectedProject = MutableStateFlow("")
    val query = MutableStateFlow("")
    val filter = MutableStateFlow(FinderFilter())
    val error = MutableStateFlow(false)
    val busy = MutableStateFlow(false)
    private val running=java.util.concurrent.atomic.AtomicInteger(0)
    val openedBox = MutableStateFlow<String?>(null)
    val scanIssue = MutableStateFlow(false)
    fun resolveScan(payload: String) = run {
        val id = com.moveventory.app.domain.BoxQr.parse(payload)
        val box = id?.let { dao.boxById(it) }
        if (box == null) scanIssue.value = true else { selectedProject.value = box.projectId; openedBox.value = box.id }
    }
    // Publish a coherent view of every related table after each transaction.
    // Combining independent table streams exposed new statuses with old quantities.
    val snapshot = dao.watchSnapshot(androidx.sqlite.db.SimpleSQLiteQuery("SELECT 1"))
        .map { repository.snapshot() }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot())
    val project = combine(snapshot, selectedProject) { data, id -> data.projects.find { it.id == id } ?: data.projects.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init { viewModelScope.launch(Dispatchers.IO) {
        repository.cleanAttachmentVault()
        snapshot.map { data->data.operations.taskOptions.any { option->option.reminder && data.tasks.any { it.id==option.taskId && !it.done } } || data.planning.projectPlans.any { it.reminder=="ON" } || data.planning.quotePlans.any { it.reminder=="ON" } || data.planning.storagePlans.any { it.reminder=="ON" } || data.planning.attachmentPlans.any { it.reminder=="ON" } }
            .distinctUntilChanged().collect { TaskReminders.configure(application,it) }
    } }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    val results = combine(snapshot, project, query.debounce(120), filter, billing.state) { s, p, q, f, b -> arrayOf(s, p, q, if(b.premium) f else FinderFilter()) }
        .mapLatest { values ->
            val s = values[0] as Snapshot; val p = values[1] as Project?; val q = values[2] as String; val f = values[3] as FinderFilter
            val indexed = if (SearchText.query(q).isNotEmpty()) dao.search(SearchText.query(q)).toSet() else null
            val contents=s.items.groupBy { it.boxId }; val itemOptions=s.operations.itemOptions.associateBy { it.itemId }
            s.boxes.filter { b -> b.projectId == p?.id && (indexed == null || b.id in indexed) &&
                (!f.fragile || b.fragile || contents[b.id].orEmpty().any { itemOptions[it.id]?.fragile==true }) &&
                (!f.openFirst || b.openFirst || s.planning.boxPlans.any { it.boxId==b.id && it.priority in listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY") } || contents[b.id].orEmpty().any { itemOptions[it.id]?.priority==true }) &&
                (!f.outstanding || b.status in listOf("LOADED", "IN_TRANSIT", "READY")) &&
                (f.room.isEmpty() || b.destination == f.room) && (f.status.isEmpty() || b.status == f.status) }
                .mapNotNull { b ->
                    val base = "${b.name} ${b.code} ${b.sourceRoom} ${b.destination} ${b.location} ${b.status} ${b.notes}"
                    val items = contents[b.id].orEmpty().filter { item->SearchText.matches(q, "$base ${item.name} ${item.category} ${item.tags} ${item.description} ${itemOptions[item.id]?.condition.orEmpty()}") }
                    if (q.isNotBlank() && !SearchText.matches(q, base) && items.isEmpty()) null
                    else FinderHit(b, items, maxOf(SearchText.score(q, b.name, b.code, base), items.maxOfOrNull { SearchText.score(q, it.name, b.code, base) } ?: 0))
                }.sortedWith(compareByDescending<FinderHit> { it.score }.thenBy { it.box.code })
        }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings = application.preferences.data.map { p ->
        UserSettings(p[stringPreferencesKey("locale")] ?: "", p[booleanPreferencesKey("dark")] ?: false,
            p[booleanPreferencesKey("spoken")] ?: false, split(p[stringPreferencesKey("recent")]), split(p[stringPreferencesKey("saved")]),p[booleanPreferencesKey("app_lock")] ?: false,p[stringPreferencesKey("quiet_start")] ?: "22:00",p[stringPreferencesKey("quiet_end")] ?: "08:00")
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    fun run(action: suspend () -> Unit) { viewModelScope.launch(Dispatchers.IO) {
        synchronized(running) { running.incrementAndGet(); busy.value = true }
        try { action() } catch (_: com.moveventory.app.billing.PremiumRequired) { showPremium.value = true }
        catch (_: Exception) { error.value = true } finally { synchronized(running) { busy.value = running.decrementAndGet()>0 } }
    } }
    fun quietHours(start:String,end:String)=run { java.time.LocalTime.parse(start); java.time.LocalTime.parse(end); getApplication<Application>().preferences.edit { it[stringPreferencesKey("quiet_start")]=start; it[stringPreferencesKey("quiet_end")]=end } }
    fun setting(key: String, value: String) = run { getApplication<Application>().preferences.edit { it[stringPreferencesKey(key)] = value } }
    fun setting(key: String, value: Boolean) = run { getApplication<Application>().preferences.edit { it[booleanPreferencesKey(key)] = value } }
    fun rememberSearch(save: Boolean = false) = run {
        if (save && !billing.isPremium()) throw com.moveventory.app.billing.PremiumRequired()
        val q = query.value.trim().take(160); if (q.isEmpty()) return@run
        val key = stringPreferencesKey(if (save) "saved" else "recent")
        getApplication<Application>().preferences.edit { it[key] = (listOf(q) + split(it[key]).filter { old -> old != q }).take(8).joinToString("\u001f") }
    }
    fun saveFilter() = run {
        if (!billing.isPremium()) throw com.moveventory.app.billing.PremiumRequired()
        getApplication<Application>().preferences.edit { it[stringPreferencesKey("filter")] = com.google.gson.Gson().toJson(filter.value) }
    }
    fun loadFilter() = run {
        if (!billing.isPremium()) throw com.moveventory.app.billing.PremiumRequired()
        val json = getApplication<Application>().preferences.data.first()[stringPreferencesKey("filter")]
        if (json != null) filter.value = com.google.gson.Gson().fromJson(json, FinderFilter::class.java)
    }
    private suspend fun clearSearchState() {
        getApplication<Application>().preferences.edit { it.remove(stringPreferencesKey("recent")); it.remove(stringPreferencesKey("saved")); it.remove(stringPreferencesKey("filter")) }
        query.value=""; filter.value=FinderFilter()
    }
    fun clearSearches() = run { clearSearchState() }
    fun eraseData() = run {
        repository.deleteAll(); clearSearchState()
        billing.clearLocal()
        val context=getApplication<Application>()
        context.getSharedPreferences("reminder-deliveries",android.content.Context.MODE_PRIVATE).edit().clear().commit()
        TaskReminders.configure(context,false)
        (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(1701)
        selectedProject.value=""; openedBox.value=null
    }
    fun createProject(name: String, date: String, planned: String, currency: String, budget: String) = run {
        require(name.isNotBlank()); if (date.isNotBlank()) java.time.LocalDate.parse(date)
        java.util.Currency.getInstance(currency.uppercase(Locale.ROOT)); com.moveventory.app.domain.Money.parse(budget,currency)
        val total = planned.takeIf { it.isNotBlank() }?.toInt(); require(total == null || total > 0)
        val p = Project(name = name.trim(), movingDate = date, plannedBoxes = total, currency = currency.uppercase(Locale.ROOT), budget = budget)
        repository.saveProject(p); selectedProject.value = p.id
    }
    private fun split(value: String?) = value?.split('\u001f')?.filter { it.isNotBlank() } ?: emptyList()
    override fun onCleared() { repository.database.close(); super.onCleared() }
}
