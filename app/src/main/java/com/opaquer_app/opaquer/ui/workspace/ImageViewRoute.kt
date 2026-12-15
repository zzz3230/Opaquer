package com.opaquer_app.opaquer.ui.workspace

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme


@Composable
fun ByteArrayImage(bytes: ByteArray) {
    val bitmap = remember(bytes) {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?.asImageBitmap()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ImageViewScreenPreviewer(){
    OpaquerTheme{
        Box(Modifier.statusBarsPadding()) {
            ImageViewScreen(ImageBitmap.imageResource(R.drawable.cat))
        }
    }
}

@Composable
fun ImageViewScreen(image: ImageBitmap){
    Image(
        bitmap = image,
        contentDescription = null
    )
}

@Composable
fun ImageViewRoute(viewModel: ArchiveViewModel, fileName: String){
    val bytes = remember(fileName) {
        viewModel.getFile(fileName)
    }

    ByteArrayImage(bytes)
}