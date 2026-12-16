package org.chinendar.android

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class TranslationTest {
    private val factory=DocumentBuilderFactory.newInstance()
    private fun resources(folder:String)=File("src/main/res/$folder").listFiles()!!
        .filter { it.extension=="xml" }.flatMap { file ->
            val nodes=factory.newDocumentBuilder().parse(file).documentElement.childNodes
            (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
        }.filter { it.tagName in listOf("string","string-array","plurals") }
        .associateBy { it.getAttribute("name") }

    @Test fun localizedFormatsAndLists() {
        val base=resources("values")
        val placeholder=Regex("""%(?:([0-9]+)[$])?0?[0-9]*[dsf]""")
        fun args(s:String)=placeholder.findAll(s).map { it.value }.sorted().toList()
        for(tag in listOf("en","de","fr","it","zh","b+zh+Hant","pt","pt-rPT")) {
            val translations=if(tag=="pt-rPT") resources("values-pt")+resources("values-pt-rPT")
                else resources("values-$tag")
            for((name,original) in base) {
                val key="$tag $name"
                val local=translations.getValue(name)
                assertEquals(key,original.tagName,local.tagName)
                assertTrue(key,local.textContent.isNotBlank())
                if (original.tagName=="string") assertEquals(key,args(original.textContent),args(local.textContent))
                else {
                    val items=local.getElementsByTagName("item")
                    val src=original.getElementsByTagName("item")
                    val plural=original.tagName=="plurals"
                    if (!plural) assertEquals(key,src.length,items.length)
                    for (i in 0 until items.length) {
                        val value=items.item(i).textContent
                        assertTrue(key,value.isNotBlank())
                        assertEquals(key,args(src.item(if(plural) 0 else i).textContent),args(value))
                    }
                }
            }
        }
    }
}
