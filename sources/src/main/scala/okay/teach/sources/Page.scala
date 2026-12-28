package okay.teach.sources

import org.jsoup.Jsoup
import org.jsoup.nodes.{Element, Node, TextNode}

import scala.jdk.CollectionConverters.*

/** A WEB PAGE AS PASSAGES: what is for reading, under its headings; menus, scripts, notes' marks and pictures
 * are not */
object Page:
  private val noise = "script, style, noscript, template, nav, header, footer, aside, form, button, iframe, svg, " +
    "[role=navigation], [role=banner], [role=contentinfo], [aria-hidden=true]:not(math), sup.reference, " +
      ".mw-editsection, " +
    ".navbox, .reflist, .references, .toc, #toc"
  private val block = Set("p", "div", "section", "article", "main", "li", "ul", "ol", "dl", "dt", "dd", "tr", "table",
    "blockquote", "pre", "figure", "figcaption", "br", "hr", "body", "h1", "h2", "h3", "h4", "h5", "h6")
  /** a page's own examples and exercises (OpenStax): one passage each, what is given beside its answer */
  private val whole = "[data-type=example], [data-type=exercise], [data-type=problem-solving]"

  def passages(html: String, url: String): (String, Vector[Passage]) =
    val doc = Jsoup.parse(html, url)
    val title = doc.title.trim
    // a formula first: its hidden copy for screen readers is the only one that is text
    doc.select("*|math").asScala.foreach { m =>
      m.replaceWith(TextNode(s" ${MathText(m)} ")) }
    doc.select(noise).remove()
    // a power or an index set by letters' height: `mv<sup>2</sup>` cut out of its tags is mv2
    doc.select("sup, sub").asScala.toVector.filter(e => e.text.trim.nonEmpty && e.text.length <= 12).foreach { e =>
      val said = e.text.trim.replace('\u2212', '-')
      e.replaceWith(TextNode(if e.normalName == "sup" then s"^($said)" else s"_$said")) }
    val main = Option(doc.selectFirst("main, article, [role=main], #mw-content-text")).getOrElse(doc.body)
    (title, cut(main, title))

  private def cut(root: Element, title: String): Vector[Passage] =
    val done = Vector.newBuilder[Passage]
    var heading = title
    val now = new StringBuilder
    def close(): Unit =
      val t = now.toString.linesIterator.map(_.replaceAll("[ \\t\\u00a0]+", " ").trim).filter(_.nonEmpty).mkString("\n")
      if t.nonEmpty then done += Passage(heading, t)
      now.clear()
    def walk(n: Node): Unit = n match
      case t: TextNode => now.append(t.getWholeText.replaceAll("\\s+", " "))
      case e: Element if e.normalName.matches("h[1-6]") =>
        close(); heading = Some(e.text.trim).filter(_.nonEmpty).getOrElse(heading)
      case e: Element if e.is(whole) && e.parents.asScala.forall(!_.is(whole)) =>
        val outer = heading
        close(); inside(e); close(); heading = outer
      case e: Element => inside(e)
      case _ => ()
    def inside(e: Element): Unit =
      val apart = block(e.normalName)
      if apart then now.append('\n')
      e.childNodes.asScala.foreach { c =>
        if e.is(whole) || e.parents.asScala.exists(_.is(whole)) then flat(c) else walk(c) }
      if apart then now.append('\n') else if e.normalName == "td" || e.normalName == "th" then now.append(" | ")
    /** inside an example its headings ("Strategy", "Solution") are words of it */
    def flat(n: Node): Unit = n match
      case t: TextNode => now.append(t.getWholeText.replaceAll("\\s+", " "))
      case e: Element =>
        val apart = block(e.normalName)
        if apart then now.append('\n')
        e.childNodes.asScala.foreach(flat)
        if apart then now.append('\n')
      case _ => ()
    walk(root); close()
    done.result()
