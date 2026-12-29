package io.github.arturosource.esde

import android.app.Application

class App : Application() {
    val repository by lazy { Repository(this) }

    override fun onCreate() {
        super.onCreate()
        // Open the databases while the first frame is being prepared.
        repository.start()
    }
}
