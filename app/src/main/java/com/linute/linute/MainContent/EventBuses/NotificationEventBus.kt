package com.linute.linute.MainContent.EventBuses

import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.subjects.PublishSubject

/**
 * Created by QiFeng on 5/13/16.
 */
class NotificationEventBus private constructor() {

    private val events = PublishSubject.create<NotificationEvent>()

    val observable: Observable<NotificationEvent>
        get() = events

    fun setNotification(event: NotificationEvent) {
        events.onNext(event)
    }

    companion object {
        private var bus: NotificationEventBus? = null

        @JvmStatic
        fun getInstance(): NotificationEventBus = bus ?: NotificationEventBus().also { bus = it }
    }
}
