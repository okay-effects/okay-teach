package okay.teach.page

import okay.scala3.*
import okay.teach.{Html, SolverText, Solvers}


/** WHERE TEXTS COME FROM: a link fetched, or an HTML parsed, by whoever can, or why it could not be; and where those
 * read are kept (a book is larger than the settings hold) */
enum Library[X]:
  case Fetch(link: String) extends Library[Either[String, String]]
  case Parse(html: String) extends Library[Html]
  /** a text put on the device, whether it was; an empty one is taken away */
  case Put(id: String, text: String) extends Library[Boolean]
  case Get(id: String) extends Library[Option[String]]

object Library:
  def fetch[R[_]](link: String)(using In[Library, R]): Either[String, String] ! R = perform[Library](Fetch(link))
  def parse[R[_]](html: String)(using In[Library, R]): Html ! R = perform[Library](Parse(html))
  def put[R[_]](id: String, text: String)(using In[Library, R]): Boolean ! R = perform[Library](Put(id, text))
  def get[R[_]](id: String)(using In[Library, R]): Option[String] ! R = perform[Library](Get(id))

  /** by functions: tests */
  def by[R[_], Rest[_], A](fetched: String => Either[String, String], parsed: String => Html,
      texts: scala.collection.mutable.Map[String, String])(p: A ! R)(
      using Split[Library, R, Rest]): A ! Rest =
    handle(p, Handler.tail[Library, Rest, A, A](pure)([X] => (op: Library[X]) => op match
      case Fetch(l) => fetched(l)
      case Parse(h) => parsed(h)
      case Put(id, t) => { if t.isEmpty then texts.remove(id) else texts(id) = t; true }
      case Get(id) => texts.get(id)))

  private val wiki = ("""https?://([a-z-]+)\.(?:m\.)?(wikipedia|wikibooks|wikiversity|wikisource)\.org/wiki/""" +
    """([^?#]+)(?:[?#].*)?""").r
  /** where a link's text may be taken from by a page: Wikimedia's sites give theirs to any page by another address */
  def source(link: String): String = link.trim match
    case wiki(lang, site, title) =>
      s"https://$lang.$site.org/api/rest_v1/page/html/${title.replace("/", "%2F").replace(" ", "_")}"
    case other => other

  /** what a text is, by its look */
  enum Kind:
    /** written in the language of solvers, or meant to be: what is wrong with it */
    case Book(solvers: Either[String, Solvers])
    case Page, Pdf, Plain
  def kind(text: String): Kind =
    if text.startsWith("%PDF") then Kind.Pdf
    else if text.linesIterator.find(l => l.trim.nonEmpty && !l.startsWith("#")).exists(_.startsWith("solver ")) then
      Kind.Book(SolverText.parse(text))
    else if text.take(2000).toLowerCase.matches("(?s).*<(!doctype html|html|body|head|p|div|h1|math)\\b.*") then
      Kind.Page
    else Kind.Plain
  /** passages as the plain text that comes to them again */
  def written(passages: Vector[(String, String)]): String =
    passages.map((h, t) => (if h.isEmpty then "" else s"# ${h.replace("\n", " ")}\n") + t.trim).mkString("\n")
  /** a plain text into its passages: a line of `# ` is a heading */
  def plain(text: String): Vector[(String, String)] =
    text.linesIterator.foldLeft(Vector("" -> ""))((ps, l) =>
      if l.matches("#{1,6} .*") then ps :+ (l.dropWhile(_ == '#').trim -> "")
      else ps.init :+ (ps.last._1 -> s"${ps.last._2}$l\n"))
