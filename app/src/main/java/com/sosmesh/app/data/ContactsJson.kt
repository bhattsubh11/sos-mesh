package com.sosmesh.app.data

import org.json.JSONArray
import org.json.JSONObject

// One job: turn a List<Contact> into a String and back, because DataStore Preferences
// can only store simple values (String, Int...), not our own classes.
// Why JSON and not "name,phone": a name could itself contain a comma or quote and break a hand-made format.
object ContactsJson {

    fun encode(contacts: List<Contact>): String {
        val array = JSONArray()
        contacts.forEach { c ->
            array.put(JSONObject().put("id", c.id).put("name", c.name).put("phone", c.phone))
        }
        return array.toString()
    }

    // Defensive: stored data might be missing or corrupted. Return an empty list, never crash the SOS app.
    fun decode(json: String?): List<Contact> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                Contact(id = o.getString("id"), name = o.getString("name"), phone = o.getString("phone"))
            }
        } catch (e: org.json.JSONException) {
            emptyList()
        }
    }
}
