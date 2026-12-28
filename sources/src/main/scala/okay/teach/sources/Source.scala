package okay.teach.sources

import java.time.LocalDate

/** a heading and the text under it, a paragraph a line; an example or an exercise of the page is one passage */
final case class Passage(heading: String, text: String):
  def has(quote: String): Boolean = Source.plain(quote).nonEmpty && Source.plain(text).contains(Source.plain(quote))
  /** every sentence of these words is there, letter for letter: a question may stand in two places of a passage */
  def says(words: String): Boolean = has(words) || {
    val sentences = words.split("(?:\\.\\.\\.|…|[.?!:](?=\\s))").map(_.trim).filter(_.nonEmpty)
    sentences.nonEmpty && sentences.forall(has) }

/** LITERATURE AS IT WAS READ (specs/links.md §1): the link, its title, the day, its passages */
final case class Source(url: String, title: String, fetched: LocalDate, passages: Vector[Passage]):
  /** the first passage that has these words, letter for letter but for spaces */
  def where(quote: String): Option[Passage] = passages.find(_.has(quote))
  def text: String = (s"$url\n$title\n$fetched\n" +: passages.map(p => s"# ${p.heading}\n${p.text}\n")).mkString("\n")

object Source:
  /** letters as they are; blanks, and one sign drawn in two ways, tell nothing */
  private[sources] def plain(s: String): String = s.replaceAll("[\\s\\u00a0\\u2009\\u202f]+", "")
    .replace('\u2223', '|').replace('\u2212', '-').replace('\u2013', '-').replace('\u2019', '\'').replace('·', '⋅')

  /** a page or a PDF made a source, or why it gives nothing */
  def read(url: String, kind: String, body: Array[Byte], day: LocalDate): Either[String, Source] =
    val (title, passages) =
      if kind.contains("pdf") || body.startsWith("%PDF".getBytes) then Pdf.passages(body)
      else Page.passages(String(body, charset(kind)), url)
    val said = passages.map(_.text.length).sum
    if said < 400 then Left(s"$url: only $said characters of text (a scan, or a page drawn by a script)")
    else Right(Source(url, title, day, passages))

  private def charset(kind: String) =
    "(?i)charset=\"?([\\w-]+)".r.findFirstMatchIn(kind).map(_.group(1))
      .flatMap(n => scala.util.Try(java.nio.charset.Charset.forName(n)).toOption)
      .getOrElse(java.nio.charset.StandardCharsets.UTF_8)
