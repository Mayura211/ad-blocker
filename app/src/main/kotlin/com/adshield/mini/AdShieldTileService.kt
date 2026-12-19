package com.adshield.mini

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

/**
 * Quick Settings tile. Deliberately NOT an "active tile": the system binds this service only
 * while the panel is visible, so the state is always re-read from system settings and
 * external changes show up live. Nothing runs while the panel is closed.
 */
class AdShieldTileService : TileService() {

    private lateinit var controller: PrivateDnsController
    private lateinit var observer: DnsSettingsObserver

    override fun onCreate() {
        super.onCreate()
        controller = PrivateDnsController(this)
        observer = DnsSettingsObserver(this) { refreshTile() }
    }

    override fun onTileAdded() = refreshTile()

    override fun onStartListening() {
        observer.start()
        refreshTile()
    }

    override fun onStopListening() = observer.stop()

    override fun onClick() {
        if (isLocked) unlockAndRun { handleClick() } else handleClick()
    }

    private fun handleClick() {
        val status = controller.status()
        if (status.readiness != Readiness.READY) {
            openApp()
            return
        }
        val result = controller.toggle()
        if (result is ToggleResult.Failed) {
            Toast.makeText(this, result.error.messageRes(), Toast.LENGTH_LONG).show()
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val s = controller.status()
        tile.label = getString(R.string.tile_label)
        val subtitle: Int
        if (s.enabled) {
            tile.state = Tile.STATE_ACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_on)
            subtitle = if (s.vpnActive) R.string.tile_sub_vpn else R.string.tile_sub_on
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_off)
            subtitle = when (s.readiness) {
                Readiness.READY -> R.string.tile_sub_off
                Readiness.NO_PERMISSION -> R.string.tile_sub_setup
                Readiness.INVALID_HOSTNAME -> R.string.tile_sub_hostname
                Readiness.UNSUPPORTED -> R.string.tile_sub_unsupported
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(subtitle)
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
