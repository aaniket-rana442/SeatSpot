package com.example.smartlibrary
import com.google.firebase.firestore.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class User(val id: String, val name: String, val lib: Boolean)
data class Seat(val id: String = "", val floor: Int = 0, val number: Int = 0, val status: String = "available",
                val bookedBy: String = "", val expiresAt: Long = 0) {
    // booked personal chambers (floor 5) free themselves after 60 min
    fun eff(now: Long) = if (status == "booked" && expiresAt in 1 until now) "available" else status
}
data class Book(val id: String = "", val title: String = "", val author: String = "", val isbn: String = "",
                val category: String = "", val quantity: Long = 0)
data class Req(val id: String = "", val type: String = "", val studentId: String = "", val detail: String = "",
               val ref: String = "", val status: String = "PENDING", val time: Long = 0, val due: Long = 0)
data class Act(val id: String = "", val studentId: String = "", val text: String = "", val time: Long = 0)
data class Chamber(val id: String = "", val name: String = "", val bookedBy: String = "", val team: String = "",
                   val purpose: String = "", val size: Long = 0)

object Repo {
    private val db get() = FirebaseFirestore.getInstance()

    private fun <T : Any> live(q: Query, map: (DocumentSnapshot) -> T?) = callbackFlow<List<T>> {
        val l = q.addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.mapNotNull(map)) }
        awaitClose { l.remove() }
    }
    fun allSeats() = live(db.collection("seats")) { it.toObject(Seat::class.java)?.copy(id = it.id) }
    fun books() = live(db.collection("books")) { it.toObject(Book::class.java)?.copy(id = it.id) }
    fun requests() = live(db.collection("requests")) { it.toObject(Req::class.java)?.copy(id = it.id) }
    fun chambers() = live(db.collection("chambers")) { it.toObject(Chamber::class.java)?.copy(id = it.id) }

    suspend fun login(id: String, pw: String, lib: Boolean): User? {
        val d = db.collection(if (lib) "librarians" else "students").document(id).get().await()
        return if (d.exists() && d.getString("password") == pw) User(id, d.getString("name") ?: id, lib) else null
    }
    suspend fun register(id: String, name: String, pw: String): String? {
        val ref = db.collection("students").document(id)
        if (ref.get().await().exists()) return "Student ID already exists"
        ref.set(mapOf("name" to name, "password" to pw)).await(); return null
    }

    suspend fun bookSeat(s: Seat, sid: String): String? {
        val now = System.currentTimeMillis()
        val held = db.collection("seats").whereEqualTo("bookedBy", sid).get().await()
            .toObjects(Seat::class.java).filter { it.eff(now) == "booked" }
        if (held.isNotEmpty()) return "You already hold seat #${held[0].number} (floor ${held[0].floor}). Release it first."
        val sRef = db.collection("seats").document(s.id); val stRef = db.collection("students").document(sid)
        return try {
            db.runTransaction { t ->
                val cur = t.get(sRef).toObject(Seat::class.java)!!
                val last = t.get(stRef).getString("lastChamberDate")
                if (cur.eff(now) != "available") throw Exception("Seat was just taken")
                var exp = 0L
                if (cur.floor == 5) {
                    val today = java.time.LocalDate.now().toString()
                    if (last == today) throw Exception("Only one personal chamber booking per day")
                    exp = now + 60 * 60 * 1000L
                    t.update(stRef, "lastChamberDate", today)
                }
                t.update(sRef, mapOf("status" to "booked", "bookedBy" to sid, "expiresAt" to exp))
            }.await(); null
        } catch (e: Exception) { e.message }
    }
    suspend fun setSeat(id: String, status: String) {
        db.collection("seats").document(id).update(mapOf("status" to status, "bookedBy" to "", "expiresAt" to 0L)).await()
    }

    suspend fun bookChamber(id: String, sid: String, team: String, purpose: String, size: Long): String? {
        val ref = db.collection("chambers").document(id)
        return try {
            db.runTransaction { t ->
                if (t.get(ref).getString("bookedBy").orEmpty().isNotEmpty()) throw Exception("Already booked")
                t.update(ref, mapOf("bookedBy" to sid, "team" to team, "purpose" to purpose, "size" to size))
            }.await(); null
        } catch (e: Exception) { e.message }
    }
    suspend fun releaseChamber(id: String) {
        db.collection("chambers").document(id).update(mapOf("bookedBy" to "", "team" to "", "purpose" to "", "size" to 0L)).await()
    }

    suspend fun addReq(type: String, sid: String, detail: String, ref: String = "") {
        db.collection("requests").add(mapOf("type" to type, "studentId" to sid, "detail" to detail, "ref" to ref,
            "status" to "PENDING", "time" to System.currentTimeMillis(), "due" to 0L)).await()
        log(sid, "Requested $type: $detail")
    }
    suspend fun decide(r: Req, ok: Boolean): String? = try {
        val rRef = db.collection("requests").document(r.id)
        if (ok && r.type == "ISSUE") {
            val bRef = db.collection("books").document(r.ref)
            db.runTransaction { t ->
                val q = t.get(bRef).getLong("quantity") ?: 0L
                if (q <= 0) throw Exception("No copies left")
                t.update(bRef, "quantity", q - 1)
                t.update(rRef, mapOf("status" to "APPROVED", "due" to System.currentTimeMillis() + 14 * 86400000L))
            }.await()
        } else rRef.update("status", if (ok) "APPROVED" else "REJECTED").await()
        null
    } catch (e: Exception) { e.message }

    fun activity() = live(db.collection("activity")) { it.toObject(Act::class.java)?.copy(id = it.id) }
    suspend fun log(sid: String, text: String) {
        db.collection("activity").add(mapOf("studentId" to sid, "text" to text, "time" to System.currentTimeMillis())).await()
    }
    suspend fun addBook(b: Book) { db.collection("books").add(b.copy(id = "")).await() }

    /** Seeds sample data once (only if demo student S101 is missing). */
    suspend fun seed() {
        if (db.collection("students").document("S101").get().await().exists()) return
        val b = db.batch()
        listOf("S101" to "Aarav", "S102" to "Meera", "S103" to "Kabir").forEach { (id, n) ->
            b.set(db.collection("students").document(id), mapOf("name" to n, "password" to "1234")) }
        b.set(db.collection("librarians").document("L482"), mapOf("name" to "Head Librarian", "password" to "lib@482"))
        listOf(
            Book("", "Introduction to Algorithms", "Cormen", "9780262033848", "Computer Science", 3),
            Book("", "Clean Code", "Robert Martin", "9780132350884", "Computer Science", 2),
            Book("", "Operating System Concepts", "Silberschatz", "9781119800361", "Computer Science", 0),
            Book("", "Engineering Mathematics", "K.A. Stroud", "9781352010275", "Mathematics", 4),
            Book("", "Concepts of Physics", "H.C. Verma", "9788177091878", "Physics", 5),
            Book("", "Principles of Economics", "Mankiw", "9781305585126", "Economics", 2),
            Book("", "Database System Concepts", "Korth", "9780078022159", "Computer Science", 1),
            Book("", "Wings of Fire", "A.P.J. Abdul Kalam", "9788173711466", "Biography", 3)
        ).forEach { b.set(db.collection("books").document(), it.copy(id = "")) }
        for (i in 1..5) b.set(db.collection("chambers").document("c$i"),
            mapOf("name" to "Group Cubicle $i", "bookedBy" to "", "team" to "", "purpose" to "", "size" to 0L))
        // floor 0 = ground, 3 = iMac lab (request-based, no seats)
        mapOf(0 to 40, 2 to 100, 4 to 85, 5 to 200).forEach { (f, n) ->
            for (i in 1..n) b.set(db.collection("seats").document("f${f}_s$i"),
                mapOf("floor" to f, "number" to i, "status" to "available", "bookedBy" to "", "expiresAt" to 0L)) }
        b.commit().await()
    }
}
