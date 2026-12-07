package es.heir.phone;

import ai.eliza.plugins.notifications.NotificationMirror;
import ai.eliza.plugins.notifications.NotificationMirrorListenerService;

public final class HeirNotificationListener extends NotificationMirrorListenerService {
 @Override protected NotificationMirror mirror(){return HeirNotificationsPlugin.MIRROR;}
}
