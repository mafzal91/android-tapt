package com.linute.linute.MainContent.EventBuses

import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.subjects.PublishSubject

/**
 * Created by QiFeng on 5/7/16.
 */
class NewMessageBus private constructor() {

    private val events = PublishSubject.create<NewMessageEvent>()

    val observable: Observable<NewMessageEvent>
        get() = events

    fun setNewMessage(message: NewMessageEvent) {
        events.onNext(message)
    }

    companion object {
        private var bus: NewMessageBus? = null

        @JvmStatic
        fun getInstance(): NewMessageBus = bus ?: NewMessageBus().also { bus = it }
    }
}
