package ae.sayyara.app.data

import ae.sayyara.core.model.Id
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PreferencesDraftRepository(private val prefs: AppPreferences) : DraftRepository {
    override fun observeDrafts(vehicleId: Id): Flow<List<SavedDraft>> =
        prefs.drafts.map { all -> all.filter { it.vehicleId == vehicleId }.sortedByDescending { it.savedAt } }

    override suspend fun upsert(draft: SavedDraft) = prefs.updateDrafts { all -> all.filter { it.id != draft.id } + draft }

    override suspend fun delete(id: Id) = prefs.updateDrafts { all -> all.filter { it.id != id } }
}
