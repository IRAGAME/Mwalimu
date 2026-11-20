package bi.mwalimu.education.android

import android.content.Context
import bi.mwalimu.education.core.DefaultEducationCore
import bi.mwalimu.education.core.api.EducationCore
import bi.mwalimu.education.core.model.ProgressStore

fun createEducationCore(
    context: Context,
    progressStore: ProgressStore? = null,
): EducationCore = DefaultEducationCore(
    source = AndroidAssetContentSource(context),
    progressStore = progressStore,
)
