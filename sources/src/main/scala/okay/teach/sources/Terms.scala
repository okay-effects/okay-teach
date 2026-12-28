package okay.teach.sources

import org.jsoup.Jsoup

/**
 * WHAT A PAGE SAYS OF ITSELF AND LANGUAGE MODELS (specs/links.md §1): a source that forbids them is not read, however
 * open its licence. (OpenStax's books are Creative Commons and say they "may not be ... ingested into large language
 * models"; the first domain was read from one, 2026-12-28, and thrown away.) A person who has the permission may say
 * so; silence is no promise of anything, and the licence stays the person's to read.
 */
object Terms:
  private val model = """(?i)language models?|generative ai|artificial intelligence|\bAI\b|machine[- ]learning|data mining""".r
  private val not = ("""(?i)(may|must|can|shall|should|is|are) not\b|cannot|prohibit|forbid|not permitted|not allowed""" +
    """|without[^.]{0,60}(permission|consent)|reserves?[^.]{0,40}rights""").r
  private val use = """(?i)\btrain|ingest|scrap|crawl|\bmining\b|\buse[ds]?\b|\bfeed""".r

  /** the sentence that forbids it, or the mark in the page's head or the answer's */
  def forbids(html: String, header: String => Option[String]): Option[String] =
    val page = Jsoup.parse(html)
    def meta(name: String) = Option(page.selectFirst(s"meta[name=$name]")).map(_.attr("content"))
    val reserved = header("tdm-reservation").orElse(meta("tdm-reservation")).filter(_.trim == "1")
      .map(_ => "tdm-reservation: 1")
    val robots = (header("x-robots-tag").toVector ++ meta("robots")).find(_.toLowerCase.split("[,\\s]+").contains("noai"))
    // the terms stand apart from the matter: a page ABOUT language models has such words in its paragraphs too, so all
    // three are asked of one sentence, and that it speaks of itself
    val self = """(?i)\b(this|our|the) (book|site|website|page|content|material|work|text|publication|article)|\bcontent\b""".r
    val said = page.body.text.split("(?<=[.!?])\\s+").find(s => s.length < 900 &&
      Vector(model, not, use, self).forall(_.findFirstIn(s).nonEmpty))
    reserved.orElse(robots).orElse(said.map(s => if s.length > 240 then s.take(240) + "…" else s))
