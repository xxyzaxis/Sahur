package com.sahur.app.ui.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.request.ImageRequest
import coil3.size.Size as PictureSize
import org.jetbrains.compose.resources.stringResource

import com.sahur.app.platform.Log
import com.sahur.app.ui.AppPlatform
import com.sahur.app.ui.LocalAppPlatform
import com.sahur.app.ui.resources.*
import com.sahur.app.ui.shell.ShellState
import com.sahur.app.ui.theme.Readable
import com.sahur.app.ui.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class CopySpot(val Text: String?, val Image: Any?, val Whole: String?) {

	val IsEmpty get() = Text == null && Image == null && Whole == null

}

private class CopyNode(var Text: String?, var Image: Any?, var Whole: String?) : Modifier.Node(), TraversableNode, LayoutAwareModifierNode {

	override val traverseKey: Any get() = CopyRootNode::class
	var Place: LayoutCoordinates? = null

	override fun onPlaced(coordinates: LayoutCoordinates) {
		Place = coordinates
	}

	override fun onReset() {
		Place = null
	}

}

private data class CopyElement(val Text: String?, val Image: Any?, val Whole: String?) : ModifierNodeElement<CopyNode>() {

	override fun create() = CopyNode(Text, Image, Whole)

	override fun update(node: CopyNode) {

		node.Text = Text
		node.Image = Image
		node.Whole = Whole

	}

	override fun InspectorInfo.inspectableProperties() {
		name = "Copyable"
	}

}

fun Modifier.Copyable(Text: String? = null, Image: Any? = null, Whole: String? = null): Modifier = this then CopyElement(Text, Image, Whole)

class CopyFinder {

	internal var Root: Modifier.Node? = null

	fun Find(Spot: Offset): CopySpot {

		var Text: String? = null
		var Image: Any? = null
		var Whole: String? = null
		val Start = Root?.takeIf { it.isAttached } ?: return CopySpot(null, null, null)

		Start.traverseDescendants(CopyRootNode::class) { Item ->

			val Place = (Item as? CopyNode)?.Place?.takeIf { it.isAttached }
			if (Place != null && Place.boundsInWindow().contains(Spot)) {

				Item.Text?.takeIf { it.isNotBlank() }?.let { Text = it }
				Item.Image?.let { Image = it }
				Item.Whole?.let { Whole = it }

			}
			TraverseDescendantsAction.ContinueTraversal

		}

		return CopySpot(Text, Image, Whole)

	}

}

private class CopyRootNode(var Finder: CopyFinder) : Modifier.Node(), TraversableNode {

	override val traverseKey: Any get() = CopyRootNode::class

	override fun onAttach() {
		Finder.Root = this
	}

	override fun onDetach() {
		if (Finder.Root === this) Finder.Root = null
	}

}

private data class CopyRootElement(val Finder: CopyFinder) : ModifierNodeElement<CopyRootNode>() {

	override fun create() = CopyRootNode(Finder)

	override fun update(node: CopyRootNode) {

		node.Finder = Finder
		Finder.Root = node

	}

	override fun InspectorInfo.inspectableProperties() {
		name = "CopyRoot"
	}

}

fun Modifier.CopyRoot(Finder: CopyFinder): Modifier = this then CopyRootElement(Finder)

private suspend fun CopyPicture(Platform: AppPlatform, Context: PlatformContext, Source: Any) {

	val Url = (Source as? String)?.replace("ab67616d00004851", "ab67616d0000b273")?.replace("ab67616d00001e02", "ab67616d0000b273") ?: Source
	val Loader = SingletonImageLoader.get(Context)

	try {

		val Picture = Loader.execute(ImageRequest.Builder(Context).data(Url).size(PictureSize.ORIGINAL).Readable().build()).image
			?: Loader.execute(ImageRequest.Builder(Context).data(Source).Readable().build()).image
		if (Picture == null || Picture.width <= 0 || Picture.height <= 0) return Platform.toast(Res.string.copy_failed)

		val Whole = Size(Picture.width.toFloat(), Picture.height.toFloat())
		val Bitmap = ImageBitmap(Picture.width, Picture.height)
		CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(Bitmap), Whole) { with(Picture.asPainter(Context)) { draw(Whole) } }
		Platform.toast(if (Platform.CopyImage(Bitmap)) Res.string.copy_done else Res.string.copy_failed)

	} catch (Problem: CancellationException) {
		throw Problem
	} catch (Problem: Exception) {

		Log.w("[Copy]", "the image was not copied: ${Problem.message}")
		Platform.toast(Res.string.copy_failed)

	}

}

@Composable
fun CopyRows(Spot: CopySpot, OnDone: () -> Unit) {

	val Platform = LocalAppPlatform.current
	val Context = LocalPlatformContext.current

	@Composable
	fun TextRow(Label: String, Value: String) {
		SheetRow(Glyphs.Copy, Label, Value.lineSequence().first { it.isNotBlank() }.trim().let { if (it.length > 60) it.take(60) + "…" else it }) {

			Platform.copyToClipboard("Sahur", Value)
			Platform.toast(Res.string.copy_done)
			OnDone()

		}
	}

	Spot.Text?.let { TextRow(stringResource(Res.string.copy_text), it) }
	Spot.Whole?.let { TextRow(stringResource(Res.string.copy_lyrics), it) }
	Spot.Image?.takeIf { Platform.CanCopyImages }?.let { Source ->
		SheetRow(Glyphs.Picture, stringResource(Res.string.copy_image)) {

			ShellState.Scope.launch { CopyPicture(Platform, Context, Source) }
			OnDone()

		}
	}

}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CopyMenu() {

	val Spot = ShellState.CopyMenu ?: return
	ModalBottomSheet({ ShellState.CopyMenu = null }) {
		Column(Modifier.padding(6.dp)) { CopyRows(Spot) { ShellState.CopyMenu = null } }
	}

}

@Composable
fun Text(
	text: String,
	modifier: Modifier = Modifier,
	color: Color = Color.Unspecified,
	fontSize: TextUnit = TextUnit.Unspecified,
	fontStyle: FontStyle? = null,
	fontWeight: FontWeight? = null,
	fontFamily: FontFamily? = null,
	letterSpacing: TextUnit = TextUnit.Unspecified,
	textDecoration: TextDecoration? = null,
	textAlign: TextAlign? = null,
	lineHeight: TextUnit = TextUnit.Unspecified,
	overflow: TextOverflow = TextOverflow.Clip,
	softWrap: Boolean = true,
	maxLines: Int = Int.MAX_VALUE,
	minLines: Int = 1,
	onTextLayout: ((TextLayoutResult) -> Unit)? = null,
	style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
	text = text, modifier = modifier.Copyable(text), color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration,
	textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style,
)

@Composable
fun Text(
	text: AnnotatedString,
	modifier: Modifier = Modifier,
	color: Color = Color.Unspecified,
	fontSize: TextUnit = TextUnit.Unspecified,
	fontWeight: FontWeight? = null,
	textAlign: TextAlign? = null,
	lineHeight: TextUnit = TextUnit.Unspecified,
	overflow: TextOverflow = TextOverflow.Clip,
	maxLines: Int = Int.MAX_VALUE,
	style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
	text = text, modifier = modifier.Copyable(text.text), color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, maxLines = maxLines, style = style,
)

@Composable
fun AsyncImage(
	model: Any?,
	contentDescription: String?,
	modifier: Modifier = Modifier,
	onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
	alignment: Alignment = Alignment.Center,
	contentScale: ContentScale = ContentScale.Fit,
	alpha: Float = DefaultAlpha,
) = coil3.compose.AsyncImage(
	model = model, contentDescription = contentDescription, modifier = modifier.Copyable(Image = model), onSuccess = onSuccess, alignment = alignment, contentScale = contentScale, alpha = alpha,
)
