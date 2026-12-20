package app.omkar.lockedin.nativeui.ui.stem

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import app.omkar.lockedin.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import org.json.JSONObject

data class DiagramAsset(
    val id: String,
    val category: String,
    val slug: String,
    val title: String,
    val subject: String,
    val assetPath: String
)

object DiagramCatalog {
    fun load(context: Context): List<DiagramAsset> = runCatching {
        val raw = context.assets.open("diagrams/index.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(raw).getJSONArray("items")
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DiagramAsset(
                id = o.getString("id"),
                category = o.getString("category"),
                slug = o.getString("slug"),
                title = o.getString("title"),
                subject = o.getString("subject"),
                assetPath = o.getString("assetPath")
            )
        }
    }.getOrDefault(emptyList())
}

object SvgImageLoaderHolder {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(appContext: Context): ImageLoader =
        instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(appContext)
                .components { add(SvgDecoder.Factory()) }
                .build()
                .also { instance = it }
        }
}

@Composable
fun DiagramBrowserScreen(
    onSelectDiagram: (DiagramAsset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allItems = remember(context) { DiagramCatalog.load(context) }
    val subjects = remember(allItems) { listOf("All") + allItems.map { it.subject }.distinct().sorted() }
    var selectedSubject by remember { mutableStateOf("All") }
    val filtered = remember(allItems, selectedSubject) {
        if (selectedSubject == "All") allItems else allItems.filter { it.subject == selectedSubject }
    }
    val svgLoader = remember(context.applicationContext) {
        SvgImageLoaderHolder.get(context.applicationContext)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "STEM Diagrams (${filtered.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(subjects) { subject ->
                FilterChip(
                    selected = selectedSubject == subject,
                    onClick = { selectedSubject = subject },
                    label = { Text(subject, maxLines = 1, softWrap = false) }
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDiagram(item) }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data("file:///android_asset/${item.assetPath}")
                                .build(),
                            imageLoader = svgLoader,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Text(
                            text = item.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
