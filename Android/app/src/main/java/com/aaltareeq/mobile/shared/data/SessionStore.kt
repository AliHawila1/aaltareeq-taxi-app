package com.aaltareeq.mobile.shared.data

import com.aaltareeq.mobile.shared.domain.Session

object SessionStore {
    var currentSession: Session? = null
    var firebaseToken: String? = null
}
