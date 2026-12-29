package okay.teach.sources

import okay.teach.Html
import org.jsoup.Jsoup
import org.jsoup.nodes.{Element, Node, TextNode}

import scala.jdk.CollectionConverters.*

/** A WEB PAGE AS PASSAGES (`Html.passages`), parsed by jsoup */
object Page:
  def passages(html: String, url: String): (String, Vector[Passage]) =
    val (title, ps) = Html.passages(tree(Jsoup.parse(html, url)).getOrElse(Html.Text("")))
    (title, ps.map(Passage(_, _)))

  private def tree(n: Node): Option[Html] = n match
    case t: TextNode => Some(Html.Text(t.getWholeText))
    // `mml:mfrac` is `mfrac`
    case e: Element => Some(Html.Element(e.normalName.split(':').last,
      e.attributes.asScala.map(a => a.getKey.toLowerCase -> a.getValue).toMap,
      e.childNodes.asScala.toVector.flatMap(tree)))
    case _ => None
