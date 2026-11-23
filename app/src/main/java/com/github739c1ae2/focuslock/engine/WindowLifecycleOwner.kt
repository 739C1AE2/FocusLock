package com.github739c1ae2.focuslock.engine

import android.view.View
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** 同一段锁定期间保留业务状态，窗口隐藏时只停止界面生命周期。 */
class WindowLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        field = LifecycleRegistry(this)
    override val viewModelStore = ViewModelStore()
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry


    init {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycle.currentState = Lifecycle.State.CREATED
    }


    @MainThread
    fun onAttach() {
        check(lifecycle.currentState != Lifecycle.State.DESTROYED) {
            "Cannot attach a destroyed window lifecycle owner"
        }
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    @MainThread
    fun onDetach() {
        if (lifecycle.currentState != Lifecycle.State.DESTROYED) {
            lifecycle.currentState = Lifecycle.State.CREATED
        }
    }

    @MainThread
    fun onDestroy() {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) return
        lifecycle.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }

    fun attachToView(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }
}
