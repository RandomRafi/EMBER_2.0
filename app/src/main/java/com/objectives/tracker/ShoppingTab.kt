package com.objectives.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShoppingTab(list: List<ShopItem>, pad: PaddingValues, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(ShopCats[0]) }
    val checkedCount = list.count { it.checked }

    fun add() {
        val t = text.trim()
        if (t.isNotEmpty()) {
            Store.saveShop(ctx, Store.loadShop(ctx) + ShopItem(Store.nextId(ctx), t, cat))
            text = ""
            onChanged()
        }
    }

    Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                label = { Text("Add an item") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { add() }) { Icon(Icons.Default.Add, "Add item", tint = Orange) }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShopCats.forEach { c -> FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) }) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("$checkedCount of ${list.size} checked", color = Dim, fontSize = 13.sp)
            if (checkedCount > 0) TextButton(onClick = {
                Store.saveShop(ctx, Store.loadShop(ctx).filter { !it.checked })
                onChanged()
            }) { Text("Clear checked") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (list.isEmpty()) item {
                Text("Your list is empty. Add groceries or anything else you need to get.", color = Dim, modifier = Modifier.padding(top = 12.dp))
            }
            ShopCats.forEach { c ->
                val group = list.filter { it.category == c }.sortedBy { it.checked }
                if (group.isNotEmpty()) {
                    item(key = "header_$c") {
                        Text(c, color = Orange, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                    }
                    items(group, key = { it.id }) { i ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                Store.saveShop(ctx, Store.loadShop(ctx).map { if (it.id == i.id) it.copy(checked = !it.checked) else it })
                                onChanged()
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = i.checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                            Text(
                                i.name,
                                modifier = Modifier.weight(1f),
                                color = if (i.checked) Dim else Color.White,
                                textDecoration = if (i.checked) TextDecoration.LineThrough else TextDecoration.None
                            )
                            IconButton(onClick = {
                                Store.saveShop(ctx, Store.loadShop(ctx).filter { it.id != i.id })
                                onChanged()
                            }) { Icon(Icons.Default.Delete, "Delete item", tint = Color(0xFF888888)) }
                        }
                    }
                }
            }
        }
    }
}
