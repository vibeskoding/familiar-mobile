package com.vibeskoding.familiar.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.vibeskoding.familiar.app.presentation.home.HomeModel
import com.vibeskoding.familiar.app.ui.home.Fold
import com.vibeskoding.familiar.app.ui.home.FoldAxis
import com.vibeskoding.familiar.app.ui.home.HomeActions
import com.vibeskoding.familiar.app.ui.home.HomeScreen
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The single activity. The connection to the computer lives only while it is visible. */
class MainActivity : ComponentActivity() {
    private val container by lazy { (application as FamiliarApplication).container }
    private val model: HomeModel by viewModels { container.homeModels }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.watch() } }
        val folds = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this).map(::separatingFold)
        val actions = homeActions()
        setContent {
            val ui by model.ui.collectAsState()
            val fold by remember { folds }.collectAsState(initial = null)
            FamiliarTheme { HomeScreen(ui, actions, container.agentCopy, fold) }
        }
    }

    private fun homeActions() = HomeActions(
        save = model::save,
        select = model::select,
        remove = model::remove,
        refresh = model::refresh,
        trustIdentity = model::trustIdentity,
        loadPhoneKey = model::loadPhoneKey,
        copy = ::copy,
        share = ::share,
    )

    /** A fold matters only while it splits the window: half open, or a hinge between two displays. */
    private fun separatingFold(layout: WindowLayoutInfo): Fold? =
        layout.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull { it.isSeparating }?.let {
            when (it.orientation) {
                FoldingFeature.Orientation.VERTICAL -> Fold(FoldAxis.Vertical, it.bounds.left, it.bounds.right)
                else -> Fold(FoldAxis.Horizontal, it.bounds.top, it.bounds.bottom)
            }
        }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title, text))
    }

    /** Only public text is ever shared: the key line and the command with it (DEC-116). */
    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.share_title)))
    }
}
