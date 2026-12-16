package com.sosmesh.app.data

import java.util.UUID

// MODEL: one trusted contact. A "data class" gives us equals(), copy() and toString() for free.
// Why an id: two people could share a name, so removing must target a unique id, not the name.
data class Contact(
    val name: String,
    val phone: String,
    val id: String = UUID.randomUUID().toString(),
)
