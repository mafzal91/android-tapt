package com.linute.linute.MainContent.CreateContent.Gallery

/**
 * Created by QiFeng on 9/5/16.
 */
class BucketItem(@JvmField val id: String, @JvmField val name: String?) {

    override fun equals(other: Any?): Boolean = other is BucketItem && other.id == id

    override fun hashCode(): Int = id.hashCode()

    /** The gallery's drop-down list shows this. Kotlin doesn't allow null here; both show an empty row. */
    override fun toString(): String = name.orEmpty()
}
