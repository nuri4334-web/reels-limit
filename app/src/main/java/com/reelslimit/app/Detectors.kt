package com.reelslimit.app

import android.view.accessibility.AccessibilityNodeInfo

/** Hangi kısa video ekranında olduğumuz. */
enum class Surface { NONE, INSTAGRAM_APP, YOUTUBE_SHORTS }

/** true: Instagram'ın TAMAMI sayılır ve limit dolunca tamamen kapanır. false: sadece Reels. */
const val INSTAGRAM_WHOLE_APP = true

/** content-description eşleşmesi. requireSelected=true ise sadece seçili (aktif) sekme sayılır. */
data class DescRule(val keyword: String, val requireSelected: Boolean)

/**
 * Reels / Shorts algılama kuralları.
 * Instagram veya YouTube güncellenip algılama bozulursa SADECE bu dosyadaki listeleri güncelle.
 * (Ana ekranda başlığa 7 kez dokunup debug modunu açarak güncel view-id'leri görebilirsin.)
 */
object Detectors {
    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_YOUTUBE = "com.google.android.youtube"
    val PACKAGES = setOf(PKG_INSTAGRAM, PKG_YOUTUBE)

    // ---- Instagram ----
    /** view-id içinde geçerse Reels ekranı sayılır (küçük harfle karşılaştırılır). */
    val INSTAGRAM_ID_KEYWORDS = listOf("clips_viewer")
    val INSTAGRAM_ID_EXCLUDES = listOf<String>()
    val INSTAGRAM_DESC_RULES = listOf(
        DescRule("reels", requireSelected = true), // alt çubuktaki seçili "Reels" sekmesi
    )

    // ---- YouTube ----
    val YOUTUBE_ID_KEYWORDS = listOf("reel_recycler", "reel_player", "shorts")
    /** Ana sayfadaki Shorts rafı / alt sekme gibi normal ekranlarda geçen id'leri yok say. */
    val YOUTUBE_ID_EXCLUDES = listOf("shelf", "pivot", "tab", "chip")
    val YOUTUBE_DESC_RULES = listOf(
        DescRule("shorts", requireSelected = true), // alt çubuktaki seçili "Shorts" sekmesi
    )

    // ---- Tarama sınırları (performans) ----
    const val MAX_NODES = 700
    const val MAX_DEPTH = 40

    /**
     * Verilen pencere kökünde Reels/Shorts var mı?
     * collector verilirse (debug modu) ekrandaki tüm id/description'lar ona eklenir ve erken çıkış yapılmaz.
     */
    fun detect(root: AccessibilityNodeInfo, collector: MutableCollection<String>? = null): Surface {
        val pkg = root.packageName?.toString() ?: return Surface.NONE
        if (pkg == PKG_INSTAGRAM && INSTAGRAM_WHOLE_APP && collector == null) return Surface.INSTAGRAM_APP
        val walk = when (pkg) {
            PKG_INSTAGRAM -> Walk(pkg, INSTAGRAM_ID_KEYWORDS, INSTAGRAM_ID_EXCLUDES, INSTAGRAM_DESC_RULES, collector)
            PKG_YOUTUBE -> Walk(pkg, YOUTUBE_ID_KEYWORDS, YOUTUBE_ID_EXCLUDES, YOUTUBE_DESC_RULES, collector)
            else -> return Surface.NONE
        }
        walk.visit(root, 0)
        if (pkg == PKG_INSTAGRAM && INSTAGRAM_WHOLE_APP) return Surface.INSTAGRAM_APP
        if (!walk.found) return Surface.NONE
        return if (pkg == PKG_INSTAGRAM) Surface.INSTAGRAM_APP else Surface.YOUTUBE_SHORTS
    }

    private class Walk(
        val pkg: String,
        val idKeys: List<String>,
        val idExcludes: List<String>,
        val descRules: List<DescRule>,
        val collector: MutableCollection<String>?,
    ) {
        var found = false
        private var count = 0

        fun visit(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > MAX_DEPTH || count >= MAX_NODES) return
            if (found && collector == null) return
            count++

            val id = node.viewIdResourceName?.lowercase()
            val desc = node.contentDescription?.toString()
            val descLower = desc?.lowercase()

            if (collector != null && (id != null || !desc.isNullOrBlank())) {
                val shortId = id?.substringAfter(":id/") ?: "-"
                val shortPkg = pkg.substringAfterLast('.')
                collector.add("$shortPkg | $shortId | ${desc ?: ""}")
            }

            if (!found) {
                if (id != null && node.isVisibleToUser &&
                    idKeys.any { id.contains(it) } && idExcludes.none { id.contains(it) }
                ) {
                    found = true
                } else if (descLower != null && node.isVisibleToUser &&
                    descRules.any { descLower.contains(it.keyword) && (!it.requireSelected || node.isSelected) }
                ) {
                    found = true
                }
            }

            for (i in 0 until node.childCount) {
                visit(node.getChild(i), depth + 1)
                if (found && collector == null) return
            }
        }
    }
}
