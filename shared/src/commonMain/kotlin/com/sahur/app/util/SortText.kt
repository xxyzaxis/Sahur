package com.sahur.app.util

fun String.foldForSort(): String = lowercase().map { Letter ->
	when (Letter) {
		in "áàâäãåāăą" -> 'a'
		in "éèêëēėęě" -> 'e'
		in "íìîïīį" -> 'i'
		in "óòôöõøōő" -> 'o'
		in "úùûüūůűų" -> 'u'
		in "ýÿ" -> 'y'
		in "čćç" -> 'c'
		in "ďđ" -> 'd'
		in "ľĺł" -> 'l'
		in "ňńñ" -> 'n'
		in "řŕ" -> 'r'
		in "šśş" -> 's'
		in "ťţ" -> 't'
		in "žźż" -> 'z'
		else -> Letter
	}
}.joinToString("").trim()
