package za.co.stratatrace.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import za.co.stratatrace.mobile.data.repository.StrataTraceRepository

class AppViewModelFactory(
    private val repository: StrataTraceRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AppViewModel::class.java))
        return AppViewModel(repository) as T
    }
}
