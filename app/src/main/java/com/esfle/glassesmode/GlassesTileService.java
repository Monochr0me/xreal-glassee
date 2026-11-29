package com.esfle.glassesmode;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/**
 * Quick Settings tile: a second way to turn glasses mode on and off, without the volume buttons.
 * Greyed out while no glasses are connected (it can still turn the mode off).
 */
public class GlassesTileService extends TileService {

    /** Asks Android to redraw the tile (if the person has added it). Safe to call at any time. */
    static void requestRefresh(Context context) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, GlassesTileService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onStartListening() {
        refresh();
    }

    @Override
    public void onClick() {
        if (isLocked()) {
            unlockAndRun(this::handleClick);
        } else {
            handleClick();
        }
    }

    private void handleClick() {
        GlassesService service = GlassesService.instance;
        if (service == null) {
            // The accessibility service isn't on yet: open the setup screen.
            Intent intent = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
            return;
        }
        String problem = service.toggleFromUi();
        if (problem != null) {
            Toast.makeText(this, problem, Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void refresh() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        GlassesService service = GlassesService.instance;
        if (service == null) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle("Tap to set up");
        } else if (service.isActive()) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setSubtitle("On");
        } else if (service.isGlassesConnected()) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle("Off");
        } else {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle("No glasses");
        }
        tile.updateTile();
    }
}
