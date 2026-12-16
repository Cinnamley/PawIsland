package com.cinnamley.pawisland;

import android.service.notification.NotificationListenerService;

// The system grants media-session access through this component.
// We intentionally do not read notification contents.
public final class MediaAccess extends NotificationListenerService {}
