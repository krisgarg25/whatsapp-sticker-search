package app.stickerfind.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import app.stickerfind.R

/** The ways out of the app to its pages. Each opens in another app, so none needs the internet here. */
object Links {
    private const val STORE = "https://play.google.com/store/apps/details?id=app.stickerfind"
    private const val GITHUB = "https://github.com/krisgarg25/whatsapp-sticker-search"
    private const val PRIVACY = "https://stickersearch.krisgarg.in/privacy/"

    /** The app's page in the Play Store app, or on the web where there is no Play Store. */
    fun rate(ctx: Context) {
        if (!open(ctx, "market://details?id=app.stickerfind", quiet = true)) open(ctx, STORE)
    }

    /** The same page, for getting a newer version from. */
    fun store(ctx: Context) = rate(ctx)

    /** The app's page, saying where whoever follows it came from ([from] shows up in Play Console, and nothing about them). */
    fun address(from: String) = "$STORE&referrer=utm_source%3D$from%26utm_medium%3Dapp"

    fun star(ctx: Context) = open(ctx, GITHUB)

    fun report(ctx: Context) = open(ctx, "$GITHUB/issues")

    fun privacy(ctx: Context) = open(ctx, PRIVACY)

    fun share(ctx: Context) {
        val text = ctx.getString(R.string.share_text, address("friend"))
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }

    private fun open(ctx: Context, address: String, quiet: Boolean = false): Boolean = try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
        true
    } catch (e: Exception) {
        if (!quiet) Toast.makeText(ctx, address, Toast.LENGTH_LONG).show()
        false
    }
}
