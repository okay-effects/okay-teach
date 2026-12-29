package okay.teach

/** A PAGE AS A TREE, whoever parsed it (jsoup, a browser): names in small letters, with no prefix */
enum Html:
  case Text(text: String)
  case Element(name: String, attributes: Map[String, String], kids: Vector[Html])

/**
 * A WEB PAGE AS PASSAGES: what is for reading, under its headings, its formulas (MathML) as a person would type them;
 * menus, scripts, notes' marks and pictures are not. One reading for the program (`sources`) and for the page.
 */
object Html:
  /** the page's title and its passages, each (heading, text) with a paragraph a line */
  def passages(page: Html): (String, Vector[(String, String)]) =
    val all = elements(page)
    val title = all.find(_.name == "title").fold("")(e => spaced(text(e)).trim)
    val clean = cleaned(page).getOrElse(Text(""))
    val bodies = elements(clean)
    val main = bodies.find(e => e.name == "main" || e.name == "article" || e.attributes.get("role").contains("main") ||
      e.attributes.get("id").contains("mw-content-text")).orElse(bodies.find(_.name == "body")).getOrElse(clean)
    (title, cut(main, title))

  private def elements(n: Html): Iterator[Element] = n match
    case e: Element => Iterator(e) ++ e.kids.iterator.flatMap(elements)
    case _ => Iterator.empty
  private def text(n: Html): String = n match
    case Text(t) => t
    case Element(_, _, ks) => ks.map(text).mkString
  private def spaced(s: String) = s.replaceAll("\\s+", " ")

  private val silent = Set("script", "style", "noscript", "template", "nav", "header", "footer", "aside", "form",
    "button", "iframe", "svg")
  private val roles = Set("navigation", "banner", "contentinfo")
  private val notes = Set("mw-editsection", "navbox", "reflist", "references", "toc")
  private def classes(e: Element) = e.attributes.getOrElse("class", "").split("\\s+").toSet
  private def noise(e: Element): Boolean =
    silent(e.name) || e.attributes.get("role").exists(roles) || e.attributes.get("aria-hidden").contains("true") ||
      e.name == "sup" && classes(e)("reference") || classes(e).exists(notes) || e.attributes.get("id").contains("toc")

  /** formulas and raised signs as text, what is not for reading dropped */
  private def cleaned(n: Html): Option[Html] = n match
    // a formula first: its hidden copy for screen readers is the only one that is text
    case e: Element if e.name == "math" => Some(Text(s" ${MathText(e)} "))
    case e: Element if noise(e) => None
    case e: Element =>
      val kids = e.kids.flatMap(cleaned)
      // a power or an index set by letters' height: `mv<sup>2</sup>` cut out of its tags is mv2
      val said = if e.name == "sup" || e.name == "sub" then spaced(kids.map(text).mkString).trim else ""
      Some(if said.isEmpty || said.length > 12 then e.copy(kids = kids)
        else if e.name == "sup" then Text(s"^(${said.replace('\u2212', '-')})")
        else Text(s"_${said.replace('\u2212', '-')}"))
    case t => Some(t)

  private val block = Set("p", "div", "section", "article", "main", "li", "ul", "ol", "dl", "dt", "dd", "tr", "table",
    "blockquote", "pre", "figure", "figcaption", "br", "hr", "body", "h1", "h2", "h3", "h4", "h5", "h6")
  /** a page's own examples and exercises (OpenStax): one passage each, what is given beside its answer */
  private def whole(e: Element) = e.attributes.get("data-type").exists(Set("example", "exercise", "problem-solving"))

  private def cut(root: Html, title: String): Vector[(String, String)] =
    val done = Vector.newBuilder[(String, String)]
    var heading = title
    val now = new StringBuilder
    def close(): Unit =
      val t = now.toString.linesIterator.map(_.replaceAll("[ \\t\\u00a0]+", " ").trim).filter(_.nonEmpty).mkString("\n")
      if t.nonEmpty then done += heading -> t
      now.clear()
    /** `in` an example its headings ("Strategy", "Solution") are words of it */
    def walk(n: Html, in: Boolean): Unit = n match
      case Text(t) => now.append(spaced(t))
      case e: Element if !in && e.name.matches("h[1-6]") =>
        close(); heading = Some(spaced(text(e)).trim).filter(_.nonEmpty).getOrElse(heading)
      case e: Element if !in && whole(e) =>
        val outer = heading
        close(); inside(e, true); close(); heading = outer
      case e: Element => inside(e, in)
    def inside(e: Element, in: Boolean): Unit =
      if block(e.name) then now.append('\n')
      e.kids.foreach(walk(_, in))
      if block(e.name) then now.append('\n') else if !in && (e.name == "td" || e.name == "th") then now.append(" | ")
    walk(root, false); close()
    done.result()

/** A FORMULA OF A PAGE (MathML) AS A PERSON WOULD TYPE IT: `KE = (1)/(2) m v^(2)`. What is above and below a line, a
 * power and a root are kept by marks; how it is drawn is dropped */
object MathText:
  import Html.{Element, Text}

  def apply(math: Element): String =
    of(math).replaceAll("[\\u2061\\u2062\\u2063\\u2064\\u200b]", " ").replace('\u2212', '-')
      .replaceAll("\\s+", " ")
      .replaceAll("(\\d) ?\\. ?(?=\\d)", "$1.").trim   // "9 . 80" is one number set in pieces

  private def of(e: Element): String =
    val kids = e.kids.collect { case k: Element if !dropped(k.name) => k }
    (e.name, kids) match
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
      case (_, Vector()) => e.kids.collect { case Text(t) => t }.mkString.trim
      case (_, ks) => ks.map(of).mkString(" ")

  private val dropped = Set("annotation", "annotation-xml", "maction", "mphantom")
  private def tight(s: String) = s.replaceAll("\\s+", "")
  private def raised(base: String, to: String) = to.trim match
    case "\u2032" => s"$base'"
    case "\u00b0" | "\u2218" => s"$base°"
    case n => s"$base^(${n.trim})"
