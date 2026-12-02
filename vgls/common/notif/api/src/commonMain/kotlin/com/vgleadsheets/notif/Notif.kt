package com.vgleadsheets.notif

import com.vgleadsheets.strings.VglsStringId

/** SAGE's notification, titled with a [VglsStringId] and sorted into a [NotifCategory]. */
typealias Notif = net.sigmabeta.sage.notif.Notif<VglsStringId, NotifCategory>

typealias NotifState = net.sigmabeta.sage.notif.NotifState<VglsStringId, NotifCategory>

typealias NotifManager = net.sigmabeta.sage.notif.NotifManager<VglsStringId, NotifCategory>
