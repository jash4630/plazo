package app.plazo

import android.app.Application
import app.plazo.data.Repository
import app.plazo.i18n.I18n
import app.plazo.reminders.Notifier
import app.plazo.reminders.Push
import app.plazo.reminders.SyncWorker

class PlazoApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        I18n.load(this)
        repository = Repository(this)
        Notifier.createChannels(this)
        SyncWorker.schedule(this)
        if (repository.userId != null) Push.register(this)
    }
}
