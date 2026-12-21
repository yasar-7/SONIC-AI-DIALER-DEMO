package com.example.sonicdialer.data.repository

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.ContactPhoneEntry
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactsRepository(private val context: Context) {

  fun hasReadContactsPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
      PackageManager.PERMISSION_GRANTED

  fun hasWriteContactsPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
      PackageManager.PERMISSION_GRANTED

  suspend fun loadAllContacts(): List<ContactItem> = withContext(Dispatchers.IO) {
    if (!hasReadContactsPermission()) return@withContext emptyList()

    val projection = arrayOf(
      ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
      ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
      ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
      ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
      ContactsContract.CommonDataKinds.Phone.STARRED,
      ContactsContract.CommonDataKinds.Phone.NUMBER,
      ContactsContract.CommonDataKinds.Phone.TYPE,
      ContactsContract.CommonDataKinds.Phone.LABEL
    )

    val byContactId = LinkedHashMap<Long, MutableContactBuilder>()
    context.contentResolver.query(
      ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
      projection,
      null,
      null,
      "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
    )?.use { cursor ->
      val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
      val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
      val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
      val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
      val starredIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
      val numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
      val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
      val labelIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)

      while (cursor.moveToNext()) {
        val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
        val lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx).orEmpty() else ""
        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().ifBlank { "Unnamed" } else "Unnamed"
        val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
        val starred = if (starredIdx >= 0) cursor.getInt(starredIdx) == 1 else false
        val rawNumber = if (numberIdx >= 0) cursor.getString(numberIdx).orEmpty() else ""
        if (rawNumber.isBlank()) continue
        val typeInt = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
        val customLabel = if (labelIdx >= 0) cursor.getString(labelIdx) else null
        val typeLabel = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
          context.resources,
          typeInt,
          customLabel
        ).toString()

        val builder = byContactId.getOrPut(id) {
          MutableContactBuilder(id, lookupKey, name, photo, starred)
        }
        val normalized = PhoneNumberUtils.normalize(rawNumber)
        if (builder.numbers.none { PhoneNumberUtils.numbersMatch(it.normalizedNumber, normalized) }) {
          builder.numbers.add(ContactPhoneEntry(rawNumber, normalized, typeLabel))
        }
      }
    }

    byContactId.values.map { it.build() }
  }

  suspend fun lookupByNumber(phoneNumber: String): ContactLookupResult? = withContext(Dispatchers.IO) {
    if (!hasReadContactsPermission() || phoneNumber.isBlank()) return@withContext null
    val uri = Uri.withAppendedPath(
      ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
      Uri.encode(phoneNumber)
    )
    val projection = arrayOf(
      ContactsContract.PhoneLookup._ID,
      ContactsContract.PhoneLookup.LOOKUP_KEY,
      ContactsContract.PhoneLookup.DISPLAY_NAME,
      ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
    )
    runCatching {
      context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val id = cursor.getLong(0)
          val lookup = cursor.getString(1).orEmpty()
          val name = cursor.getString(2)
          val photo = cursor.getString(3)
          ContactLookupResult(id, lookup, name, photo)
        } else null
      }
    }.getOrNull()
  }

  suspend fun toggleStarred(contactId: Long, starred: Boolean): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteContactsPermission()) return@withContext false
    val values = ContentValues().apply {
      put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
    }
    val updated = runCatching {
      context.contentResolver.update(
        ContactsContract.Contacts.CONTENT_URI,
        values,
        "${ContactsContract.Contacts._ID} = ?",
        arrayOf(contactId.toString())
      )
    }.getOrDefault(0)
    updated > 0
  }

  suspend fun insertContact(
    name: String,
    phoneNumbers: List<Pair<String, Int>>
  ): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteContactsPermission() || name.isBlank()) return@withContext false
    val ops = ArrayList<ContentProviderOperation>()
    ops.add(
      ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
        .build()
    )
    ops.add(
      ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
        .withValue(
          ContactsContract.Data.MIMETYPE,
          ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
        )
        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name.trim())
        .build()
    )
    phoneNumbers.filter { it.first.isNotBlank() }.forEach { (number, type) ->
      ops.add(
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
          .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
          .withValue(
            ContactsContract.Data.MIMETYPE,
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
          )
          .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number.trim())
          .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, type)
          .build()
      )
    }
    runCatching {
      context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
      true
    }.getOrDefault(false)
  }

  suspend fun updateContact(
    contactId: Long,
    newName: String,
    newNumbers: List<Pair<String, Int>>
  ): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteContactsPermission() || newName.isBlank()) return@withContext false
    val rawIds = ArrayList<Long>()
    context.contentResolver.query(
      ContactsContract.RawContacts.CONTENT_URI,
      arrayOf(ContactsContract.RawContacts._ID),
      "${ContactsContract.RawContacts.CONTACT_ID} = ?",
      arrayOf(contactId.toString()),
      null
    )?.use { c ->
      while (c.moveToNext()) rawIds.add(c.getLong(0))
    }
    val rawId = rawIds.firstOrNull() ?: return@withContext false
    val ops = ArrayList<ContentProviderOperation>()
    ops.add(
      ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
        .withSelection(
          "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
          arrayOf(rawId.toString(), ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
        )
        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, newName.trim())
        .build()
    )
    ops.add(
      ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
        .withSelection(
          "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
          arrayOf(rawId.toString(), ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
        )
        .build()
    )
    newNumbers.filter { it.first.isNotBlank() }.forEach { (number, type) ->
      ops.add(
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
          .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
          .withValue(
            ContactsContract.Data.MIMETYPE,
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
          )
          .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number.trim())
          .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, type)
          .build()
      )
    }
    runCatching {
      context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
      true
    }.getOrDefault(false)
  }

  suspend fun deleteContact(contactId: Long): Boolean = withContext(Dispatchers.IO) {
    if (!hasWriteContactsPermission()) return@withContext false
    val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
    runCatching {
      context.contentResolver.delete(uri, null, null) > 0
    }.getOrDefault(false)
  }

  private class MutableContactBuilder(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val photoUri: String?,
    val isStarred: Boolean
  ) {
    val numbers = mutableListOf<ContactPhoneEntry>()
    fun build() = ContactItem(id, lookupKey, displayName, photoUri, isStarred, numbers.toList())
  }
}

data class ContactLookupResult(
  val contactId: Long,
  val lookupKey: String,
  val displayName: String?,
  val photoUri: String?
)
