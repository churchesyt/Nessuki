package eu.kanade.tachiyomi.data.track.anilist

import eu.kanade.tachiyomi.source.model.SAnime
import java.text.Normalizer

// ANZ -->
internal object AnimeStatus {
    private fun key(value: String?) = Normalizer.normalize(value.orEmpty().trim(), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}+"""), "")
        .uppercase()
        .replace(Regex("""[\s_-]+"""), "_")

    fun publication(value: String?): Int = when (key(value)) {
        "FINISHED", "COMPLETED", "FINALIZADO", "COMPLETO", "TERMINADO", "CONCLUIDO" -> SAnime.COMPLETED
        "RELEASING", "ONGOING", "AIRING", "EN_EMISION", "EM_EXIBICAO", "EN_CURSO" -> SAnime.ONGOING
        "NOT_YET_RELEASED", "UPCOMING", "PROXIMAMENTE", "POR_ESTRENAR", "EM_BREVE" -> SAnime.UPCOMING
        "CANCELLED", "CANCELED", "CANCELADO" -> SAnime.CANCELLED
        "HIATUS", "ON_HIATUS", "EN_PAUSA", "EM_HIATO" -> SAnime.ON_HIATUS
        else -> SAnime.UNKNOWN
    }

    fun personal(value: String?): Long? = when (key(value)) {
        "CURRENT", "WATCHING", "VIENDO", "ASSISTINDO" -> Anilist.WATCHING
        "COMPLETED", "COMPLETADO", "CONCLUIDO" -> Anilist.COMPLETED
        "PAUSED", "ON_HOLD", "EN_PAUSA", "PAUSADO" -> Anilist.ON_HOLD
        "DROPPED", "ABANDONADO" -> Anilist.DROPPED
        "PLANNING", "PLAN_TO_WATCH", "POR_VER", "PARA_VER" -> Anilist.PLAN_TO_WATCH
        "REPEATING", "REWATCHING", "VOLVIENDO_A_VER", "REASSISTINDO" -> Anilist.REWATCHING
        else -> null
    }
}
// ANZ <--
