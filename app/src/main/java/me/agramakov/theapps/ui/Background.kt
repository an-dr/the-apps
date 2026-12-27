package me.agramakov.theapps.ui

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Where screens load what they show. Tests replace it, so that nothing depends on how fast a thread is. */
internal object Background {
    var dispatcher: CoroutineDispatcher = Dispatchers.IO
}
