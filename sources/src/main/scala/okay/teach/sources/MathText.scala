package okay.teach.sources

import org.jsoup.nodes.{Element, TextNode}

import scala.jdk.CollectionConverters.*

/** A FORMULA OF A PAGE (MathML) AS A PERSON WOULD TYPE IT: `KE = (1)/(2) m v^(2)`. What is above and below a line, a
 * power and a root are kept by marks; how it is drawn is dropped */
object MathText:
  def apply(math: Element): String =
    of(math).replaceAll("[\\u2061\\u2062\\u2063\\u2064\\u200b]", " ").replace('\u2212', '-')
      .replaceAll("\\s+", " ")
      .replaceAll("(?<=\\d) ?\\. ?(?=\\d)", ".").trim   // "9 . 80" is one number set in pieces

  private def of(e: Element): String =
    val kids = e.children.asScala.toVector.filterNot(c => dropped(name(c)))
    (name(e), kids) match
      case ("mfrac", Vector(a, b)) => s"(${of(a)})/(${of(b)})"
      case ("msup", Vector(a, b)) => raised(of(a), of(b))
      case ("msub", Vector(a, b)) => s"${of(a)}_${tight(of(b))}"
      case ("msubsup", Vector(a, b, c)) => raised(s"${of(a)}_${tight(of(b))}", of(c))
      case ("msqrt", ks) => s"sqrt(${ks.map(of).mkString(" ")})"
      case ("mroot", Vector(a, b)) => s"root(${of(b)}, ${of(a)})"
      case ("mover" | "munder" | "munderover", ks) if ks.nonEmpty => of(ks.head)   // a bar, an arrow, a brace
      case ("mfenced", ks) => ks.map(of).mkString("(", ", ", ")")
      case ("mtable", ks) => ks.map(of).mkString("; ")
      case ("mspace", _) => " "
      case (_, Vector()) => e.childNodes.asScala.collect { case t: TextNode => t.text }.mkString.trim
      case (_, ks) => ks.map(of).mkString(" ")

  /** `mml:mfrac` is `mfrac` */
  private def name(e: Element) = e.normalName.split(':').last
  private val dropped = Set("annotation", "annotation-xml", "maction", "mphantom")
  private def tight(s: String) = s.replaceAll("\\s+", "")
  private def raised(base: String, to: String) = to.trim match
    case "\u2032" => s"$base'"
    case "\u00b0" | "\u2218" => s"$base°"
    case n => s"$base^(${n.trim})"
