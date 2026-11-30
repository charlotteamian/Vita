package com.vita.healthtracker.domain

import androidx.annotation.StringRes
import com.vita.healthtracker.R

enum class HelpCategory(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
) {
    QUICK_START(
        id = "quick_start",
        titleRes = R.string.help_cat_quick_start,
        subtitleRes = R.string.help_cat_quick_start_sub,
    ),
    SYNC_GUIDE(
        id = "sync_guide",
        titleRes = R.string.help_cat_sync,
        subtitleRes = R.string.help_cat_sync_sub,
    ),
    FEATURES(
        id = "features",
        titleRes = R.string.help_cat_features,
        subtitleRes = R.string.help_cat_features_sub,
    ),
    BACKUP_RESTORE(
        id = "backup_restore",
        titleRes = R.string.help_cat_backup,
        subtitleRes = R.string.help_cat_backup_sub,
    ),
    FAQ(
        id = "faq",
        titleRes = R.string.help_cat_faq,
        subtitleRes = R.string.help_cat_faq_sub,
    ),
}

enum class HelpQuickAction {
    OPEN_ACCOUNT_AUTH,
}

data class QuickStartStep(
    val number: Int,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val actionLabelRes: Int? = null,
    val action: HelpQuickAction? = null,
)

data class HelpGuideCard(
    val id: String,
    val category: HelpCategory,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    val bulletResIds: List<Int>,
    @StringRes val tipRes: Int? = null,
)

data class HelpFaqItem(
    val id: String,
    @StringRes val questionRes: Int,
    @StringRes val answerRes: Int,
)

object HelpCenterCatalog {

    val categories: List<HelpCategory> = HelpCategory.entries

    val quickStartSteps: List<QuickStartStep> = listOf(
        QuickStartStep(
            number = 1,
            titleRes = R.string.help_qs_step_1_title,
            descriptionRes = R.string.help_qs_step_1_desc,
            actionLabelRes = R.string.help_qs_step_1_action,
            action = HelpQuickAction.OPEN_ACCOUNT_AUTH,
        ),
        QuickStartStep(
            number = 2,
            titleRes = R.string.help_qs_step_2_title,
            descriptionRes = R.string.help_qs_step_2_desc,
        ),
        QuickStartStep(
            number = 3,
            titleRes = R.string.help_qs_step_3_title,
            descriptionRes = R.string.help_qs_step_3_desc,
        ),
    )

    val guideCards: List<HelpGuideCard> = listOf(
        // ─── 数据同步指南 ───
        HelpGuideCard(
            id = "sync_hc",
            category = HelpCategory.SYNC_GUIDE,
            titleRes = R.string.help_sync_hc_title,
            summaryRes = R.string.help_sync_hc_summary,
            bulletResIds = listOf(
                R.string.help_sync_hc_b1,
                R.string.help_sync_hc_b2,
                R.string.help_sync_hc_b3,
            ),
            tipRes = R.string.help_sync_hc_tip,
        ),
        HelpGuideCard(
            id = "sync_garmin",
            category = HelpCategory.SYNC_GUIDE,
            titleRes = R.string.help_sync_garmin_title,
            summaryRes = R.string.help_sync_garmin_summary,
            bulletResIds = listOf(
                R.string.help_sync_garmin_b1,
                R.string.help_sync_garmin_b2,
                R.string.help_sync_garmin_b3,
            ),
            tipRes = R.string.help_sync_garmin_tip,
        ),
        HelpGuideCard(
            id = "sync_apple_phone",
            category = HelpCategory.SYNC_GUIDE,
            titleRes = R.string.help_sync_apple_phone_title,
            summaryRes = R.string.help_sync_apple_phone_summary,
            bulletResIds = listOf(
                R.string.help_sync_apple_phone_b1,
                R.string.help_sync_apple_phone_b2,
                R.string.help_sync_apple_phone_b3,
            ),
        ),
        HelpGuideCard(
            id = "sync_bg",
            category = HelpCategory.SYNC_GUIDE,
            titleRes = R.string.help_sync_bg_title,
            summaryRes = R.string.help_sync_bg_summary,
            bulletResIds = listOf(
                R.string.help_sync_bg_b1,
                R.string.help_sync_bg_b2,
            ),
            tipRes = R.string.help_sync_bg_tip,
        ),
        // ─── 核心功能说明 ───
        HelpGuideCard(
            id = "feat_today",
            category = HelpCategory.FEATURES,
            titleRes = R.string.help_feat_today_title,
            summaryRes = R.string.help_feat_today_summary,
            bulletResIds = listOf(
                R.string.help_feat_today_b1,
                R.string.help_feat_today_b2,
                R.string.help_feat_today_b3,
            ),
        ),
        HelpGuideCard(
            id = "feat_stats",
            category = HelpCategory.FEATURES,
            titleRes = R.string.help_feat_stats_title,
            summaryRes = R.string.help_feat_stats_summary,
            bulletResIds = listOf(
                R.string.help_feat_stats_b1,
                R.string.help_feat_stats_b2,
                R.string.help_feat_stats_b3,
            ),
        ),
        HelpGuideCard(
            id = "feat_life",
            category = HelpCategory.FEATURES,
            titleRes = R.string.help_feat_life_title,
            summaryRes = R.string.help_feat_life_summary,
            bulletResIds = listOf(
                R.string.help_feat_life_b1,
                R.string.help_feat_life_b2,
                R.string.help_feat_life_b3,
            ),
        ),
        HelpGuideCard(
            id = "feat_ai",
            category = HelpCategory.FEATURES,
            titleRes = R.string.help_feat_ai_title,
            summaryRes = R.string.help_feat_ai_summary,
            bulletResIds = listOf(
                R.string.help_feat_ai_b1,
                R.string.help_feat_ai_b2,
                R.string.help_feat_ai_b3,
            ),
            tipRes = R.string.help_feat_ai_tip,
        ),
        // ─── 数据备份与恢复 ───
        HelpGuideCard(
            id = "backup_flow",
            category = HelpCategory.BACKUP_RESTORE,
            titleRes = R.string.help_backup_flow_title,
            summaryRes = R.string.help_backup_flow_summary,
            bulletResIds = listOf(
                R.string.help_backup_flow_b1,
                R.string.help_backup_flow_b2,
                R.string.help_backup_flow_b3,
            ),
        ),
        HelpGuideCard(
            id = "backup_scope",
            category = HelpCategory.BACKUP_RESTORE,
            titleRes = R.string.help_backup_scope_title,
            summaryRes = R.string.help_backup_scope_summary,
            bulletResIds = listOf(
                R.string.help_backup_scope_b1,
                R.string.help_backup_scope_b2,
                R.string.help_backup_scope_b3,
            ),
            tipRes = R.string.help_backup_scope_tip,
        ),
        HelpGuideCard(
            id = "backup_update",
            category = HelpCategory.BACKUP_RESTORE,
            titleRes = R.string.help_backup_update_title,
            summaryRes = R.string.help_backup_update_summary,
            bulletResIds = listOf(
                R.string.help_backup_update_b1,
                R.string.help_backup_update_b2,
                R.string.help_backup_update_b3,
            ),
        ),
    )

    val faqItems: List<HelpFaqItem> = listOf(
        HelpFaqItem("faq_missing_data", R.string.help_faq_1_q, R.string.help_faq_1_a),
        HelpFaqItem("faq_hc_unavailable", R.string.help_faq_2_q, R.string.help_faq_2_a),
        HelpFaqItem("faq_garmin_bg", R.string.help_faq_3_q, R.string.help_faq_3_a),
        HelpFaqItem("faq_exercise_classify", R.string.help_faq_4_q, R.string.help_faq_4_a),
        HelpFaqItem("faq_exercise_edit", R.string.help_faq_5_q, R.string.help_faq_5_a),
        HelpFaqItem("faq_privacy_ai", R.string.help_faq_6_q, R.string.help_faq_6_a),
    )

    fun guidesFor(category: HelpCategory): List<HelpGuideCard> =
        guideCards.filter { it.category == category }

    fun defaultExpandedIdsFor(category: HelpCategory): Set<String> = when (category) {
        HelpCategory.QUICK_START -> emptySet()
        HelpCategory.FAQ -> setOf(faqItems.first().id)
        else -> guidesFor(category).firstOrNull()?.let { setOf(it.id) } ?: emptySet()
    }

    fun expandableIdsFor(category: HelpCategory): Set<String> = when (category) {
        HelpCategory.QUICK_START -> emptySet()
        HelpCategory.FAQ -> faqItems.map { it.id }.toSet()
        else -> guidesFor(category).map { it.id }.toSet()
    }

    fun toggleExpanded(expandedIds: Set<String>, id: String): Set<String> =
        if (id in expandedIds) expandedIds - id else expandedIds + id
}
