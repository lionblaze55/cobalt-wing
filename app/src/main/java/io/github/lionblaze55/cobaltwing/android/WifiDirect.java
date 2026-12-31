package io.github.lionblaze55.cobaltwing.android;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.net.wifi.WpsInfo;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Handler;
import android.os.Looper;
import io.github.lionblaze55.cobaltwing.game.Platform;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Connects phones directly with Wi-Fi Direct: no router, hotspot, server or internet. The host forms a group
 * and becomes its owner, and joining phones get a link to the owner's address. After that the game's
 * ordinary UDP traffic (see net.Protocol) runs over that link.
 */
final class WifiDirect {
    private final Activity activity;
    private final WifiP2pManager manager;
    private final WifiP2pManager.Channel channel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();
    private final ArrayList<Platform.Peer> peers = new ArrayList<>();
    private volatile InetAddress owner;
    private volatile String status = "";
    private volatile boolean active, registered, hosting;
    private WifiManager.MulticastLock multicast;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(a)) {
                refreshPeers();
            } else if (WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(a)) {
                refreshConnection();
            } else if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(a)) {
                int s = i.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                if (s == WifiP2pManager.WIFI_P2P_STATE_DISABLED) {
                    status = "TURN ON WI-FI TO PLAY NEARBY";
                }
            }
        }
    };

    private final Runnable rescan = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            discover();
            handler.postDelayed(this, 12000);
        }
    };

    WifiDirect(Activity a) {
        activity = a;
        WifiP2pManager m = (WifiP2pManager) a.getSystemService(Context.WIFI_P2P_SERVICE);
        channel = m == null ? null : m.initialize(a, Looper.getMainLooper(), null);
        manager = channel == null ? null : m; // Some phones have the one but not the other.
        WifiManager wm = (WifiManager) a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            multicast = wm.createMulticastLock("cobaltwing");
            multicast.setReferenceCounted(false);
        }
    }

    // ---- Coming and going with the app ----

    /** Starts listening for news about Wi-Fi Direct. */
    void resume() {
        if (registered) {
            return;
        }
        IntentFilter f = new IntentFilter();
        f.addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION);
        activity.registerReceiver(receiver, f);
        registered = true;
    }

    void pause() {
        if (registered) {
            activity.unregisterReceiver(receiver);
            registered = false;
        }
    }

    // ---- Hosting ----

    /** Forms a group for other phones to join. */
    @SuppressLint("MissingPermission")
    void startHost() {
        active = true;
        hosting = true;
        owner = null;
        takeMulticast();
        handler.post(() -> {
            if (manager == null) {
                status = "SHARED WI-FI ONLY: THIS PHONE HAS NO WI-FI DIRECT";
                return;
            }
            if (!allowed()) {
                status = "ALLOW LOCATION FOR WI-FI DIRECT. SHARED WI-FI STILL WORKS.";
                return;
            }
            status = "STARTING WI-FI DIRECT";
            // Clear any stale group first, then form a new one with this phone as owner.
            manager.removeGroup(channel, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    createGroup();
                }

                @Override
                public void onFailure(int reason) {
                    createGroup();
                }
            });
        });
    }

    /** The last step of startHost. */
    @SuppressLint("MissingPermission")
    private void createGroup() {
        try {
            manager.createGroup(channel, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    status = "WI-FI DIRECT READY. WAITING FOR PILOTS.";
                    // Staying in discovery keeps this phone visible.
                    handler.removeCallbacks(rescan);
                    handler.post(rescan);
                }

                @Override
                public void onFailure(int reason) {
                    status = "WI-FI DIRECT FAILED (" + reason + "). SHARED WI-FI STILL WORKS.";
                }
            });
        } catch (SecurityException e) {
            status = "ALLOW LOCATION FOR WI-FI DIRECT";
        }
    }

    // ---- Looking for a host ----

    /** Looks for phones that host a game. */
    void startScan() {
        active = true;
        hosting = false;
        owner = null;
        takeMulticast();
        synchronized (lock) {
            peers.clear();
        }
        handler.post(() -> {
            if (manager == null) {
                status = "SHARED WI-FI ONLY: THIS PHONE HAS NO WI-FI DIRECT";
                return;
            }
            if (!allowed()) {
                status = "ALLOW LOCATION TO FIND PHONES. SHARED WI-FI STILL WORKS.";
                return;
            }
            status = "SEARCHING. KEEP LOCATION AND WI-FI ON.";
            handler.removeCallbacks(rescan);
            handler.post(rescan);
        });
    }

    /** Asks Android to look around. It stops by itself after a while, so rescan calls this again. */
    @SuppressLint("MissingPermission")
    private void discover() {
        if (manager == null || !allowed()) {
            return;
        }
        try {
            manager.discoverPeers(channel, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {}

                @Override
                public void onFailure(int reason) {
                    if (!hosting) {
                        status = "SEARCH BUSY (" + reason + "). RETRYING.";
                    }
                }
            });
        } catch (SecurityException e) {
            status = "ALLOW LOCATION TO FIND PHONES";
        }
    }

    /** Fetches the list of phones nearby. */
    @SuppressLint("MissingPermission")
    private void refreshPeers() {
        if (manager == null || !allowed()) {
            return;
        }
        try {
            manager.requestPeers(channel, (WifiP2pManager.PeerListListener) list -> {
                ArrayList<Platform.Peer> next = new ArrayList<>();
                // Group owners first: those are the phones that are hosting.
                for (WifiP2pDevice d : list.getDeviceList()) {
                    if (d.isGroupOwner()) {
                        next.add(new Platform.Peer(clean(d.deviceName), d.deviceAddress, true));
                    }
                }
                for (WifiP2pDevice d : list.getDeviceList()) {
                    if (!d.isGroupOwner()) {
                        next.add(new Platform.Peer(clean(d.deviceName), d.deviceAddress, false));
                    }
                }
                synchronized (lock) {
                    peers.clear();
                    peers.addAll(next);
                }
            });
        } catch (SecurityException e) {
            /* Permission was revoked; the status line already asks. */
        }
    }

    private static String clean(String s) {
        String t = s == null ? "PHONE" : s.toUpperCase(Locale.ROOT);
        return t.length() > 24 ? t.substring(0, 24) : t;
    }

    List<Platform.Peer> peers() {
        synchronized (lock) {
            return new ArrayList<>(peers);
        }
    }

    // ---- Joining one ----

    /** Joins the group of a phone from the list. */
    @SuppressLint("MissingPermission")
    void connect(final String address) {
        handler.post(() -> {
            if (manager == null || !allowed()) {
                return;
            }
            WifiP2pConfig c = new WifiP2pConfig();
            c.deviceAddress = address;
            c.wps.setup = WpsInfo.PBC;
            // The host owns the group, and owner address is where the game runs.
            c.groupOwnerIntent = 0;
            status = "CONNECTING. THE HOST MAY NEED TO ACCEPT.";
            try {
                manager.connect(channel, c, new WifiP2pManager.ActionListener() {
                    @Override
                    public void onSuccess() {}

                    @Override
                    public void onFailure(int reason) {
                        status = "CONNECTION FAILED (" + reason + "). TAP THE PHONE TO RETRY.";
                    }
                });
            } catch (SecurityException e) {
                status = "ALLOW LOCATION TO CONNECT";
            }
        });
    }

    /** Finds out who the host is once the phones are connected. */
    private void refreshConnection() {
        if (manager == null) {
            return;
        }
        manager.requestConnectionInfo(channel, info -> {
            if (info == null || !info.groupFormed) {
                owner = null;
                return;
            }
            if (info.isGroupOwner) {
                if (hosting) {
                    status = "WI-FI DIRECT READY. WAITING FOR PILOTS.";
                }
            } else {
                owner = info.groupOwnerAddress;
                status = "CONNECTED WITH WI-FI DIRECT";
            }
        });
    }

    InetAddress ownerAddress() {
        return owner;
    }

    // ---- Either way ----

    /** Leaves the group and stops looking. */
    void stop() {
        boolean was = active;
        active = false;
        hosting = false;
        owner = null;
        handler.removeCallbacks(rescan);
        if (multicast != null && multicast.isHeld()) {
            multicast.release();
        }
        synchronized (lock) {
            peers.clear();
        }
        status = "";
        if (!was || manager == null) {
            return;
        }
        handler.post(() -> {
            WifiP2pManager.ActionListener quiet = new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {}

                @Override
                public void onFailure(int reason) {}
            };
            manager.stopPeerDiscovery(channel, quiet);
            manager.cancelConnect(channel, quiet);
            manager.removeGroup(channel, quiet);
        });
    }

    String status() {
        return status;
    }

    private boolean allowed() {
        return activity.checkSelfPermission(neededPermission()) == PackageManager.PERMISSION_GRANTED;
    }

    static String neededPermission() {
        // The app targets API 32, so Android uses the location permission for Wi-Fi Direct on every version.
        return Manifest.permission.ACCESS_FINE_LOCATION;
    }

    private void takeMulticast() {
        if (multicast != null && !multicast.isHeld()) {
            multicast.acquire();
        }
    }
}
