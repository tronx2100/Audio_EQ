package com.audioeq

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.audioeq.audio.MusicAppTracker
import com.audioeq.shizuku.ShizukuManager

/**
 * The app-wide [ViewModelStore] keeps the EqViewModel alive as long as the process lives (the
 * notification service keeps it running), not just while the window is open. The ViewModel is what
 * loads the per-device profile on a headset change and feeds the engine – with the window closed it
 * used to be gone, so switching headsets kept the old device's sound.
 */
class EqApp : Application(), ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override fun onCreate() {
        super.onCreate()
        MusicAppTracker.init(this)
        ShizukuManager.init(this)
    }
}
