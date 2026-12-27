package com.example.lostfound.ui.navigation

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Test

/** The routes that open an item carry only its key: no title, id or the item object. */
@OptIn(ExperimentalSerializationApi::class)
class RoutesTest {

    @Test
    fun detailsRouteHoldsOnlyTheKey() {
        val descriptor = serializer<ItemDetails>().descriptor
        assertEquals(listOf("key"), (0 until descriptor.elementsCount).map(descriptor::getElementName))
        assertEquals("kotlin.Long", descriptor.getElementDescriptor(0).serialName)
    }

    @Test
    fun editRouteHoldsOnlyTheKey() {
        val descriptor = serializer<EditItem>().descriptor
        assertEquals(listOf("key"), (0 until descriptor.elementsCount).map(descriptor::getElementName))
        assertEquals("kotlin.Long", descriptor.getElementDescriptor(0).serialName)
    }

    @Test
    fun loginSignUpListAndNewItemRoutesHaveNoArguments() {
        assertEquals(0, serializer<Login>().descriptor.elementsCount)
        assertEquals(0, serializer<SignUp>().descriptor.elementsCount)
        assertEquals(0, serializer<ItemList>().descriptor.elementsCount)
        assertEquals(0, serializer<NewItem>().descriptor.elementsCount)
    }
}
