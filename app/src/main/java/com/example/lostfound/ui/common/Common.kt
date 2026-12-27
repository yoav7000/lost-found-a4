package com.example.lostfound.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import com.example.lostfound.R

/** Which picture an [ItemPicture] shows (a file path or a URL). Read by the UI tests. */
val PictureSourceKey = SemanticsPropertyKey<String>("PictureSource")
var SemanticsPropertyReceiver.pictureSource by PictureSourceKey

/** True once Coil has loaded and drawn the picture. Read by the UI tests. */
val PictureLoadedKey = SemanticsPropertyKey<Boolean>("PictureLoaded")
var SemanticsPropertyReceiver.pictureLoaded by PictureLoadedKey

/**
 * An item's picture. [picture] is a file in the app's storage or a Firebase Storage URL; Coil loads it
 * asynchronously, with a placeholder while it loads and an error image if it can't. Without a picture
 * (null) the app's own placeholder picture shows.
 */
@Composable
fun ItemPicture(picture: String?, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val shaped = modifier.clip(MaterialTheme.shapes.medium)
    if (picture == null) {
        Image(
            painter = painterResource(R.drawable.item_picture),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = shaped,
        )
        return
    }
    var loaded by remember(picture) { mutableStateOf(false) }
    AsyncImage(
        model = pictureModel(picture),
        contentDescription = contentDescription,
        placeholder = painterResource(R.drawable.picture_loading),
        error = painterResource(R.drawable.picture_error),
        onSuccess = { loaded = true },
        onError = { loaded = false },
        contentScale = ContentScale.Crop,
        modifier = shaped.semantics {
            pictureSource = picture
            pictureLoaded = loaded
        },
    )
}

/** A URL goes to Coil as it is; a path in the app's storage as a file:// uri. */
private fun pictureModel(picture: String): String = if ("://" in picture) picture else "file://$picture"

/** A top app bar with a back arrow, for every screen except the list and Login. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopAppBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    )
}
