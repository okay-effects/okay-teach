package okay.teach.page

import okay.business.faces.Skin
import okay.business.laminar.Laminar
import okay.business.model.{Clipboard, Settings, Ui}
import okay.business.web.InThePage
import okay.effects.json.Json
import okay.scala3.*
import okay.scala3.std.*
import okay.teach.{DomainSpec, Formulas, Html}
import org.scalajs.dom

import scala.concurrent.Future
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue

/** the page: `laws.json` (what it can compute) and `reader.json` (the taught reader, if there is one) read beside it */
object InTheBrowser:
  type Browser[X] = (Async + Ui + QuestionReader + Examples + Library + Settings + Clipboard)[X]
  val skin: Skin = Skin.calm(accent = "#1f6f5c", deep = "#123f35")

  private def json(file: String): Future[Option[Json]] =
    dom.fetch(file, new dom.RequestInit { cache = dom.RequestCache.`no-cache` }).toFuture.flatMap(r =>
      if r.ok then r.text().toFuture.map(t => Some(Json.fromText(t))) else Future.successful(None))

  private def taught(j: Json): Option[Taught] =
    DomainSpec.fromJson(j("spec")).toOption.map(Taught(_, j("adapter").string,
      // no bar: none held when the reader was measured, so every reading is to be checked
      j.field("bar").fold(Double.PositiveInfinity)(_.string.toDouble)))

  /** `examples.json`, fetched when the examples are asked for */
  private def examples[R[_], Rest[_], A](lang: String)(p: A ! R)(using Split[Examples, R, Rest], In[Async, Rest])
      : A ! Rest =
    handle(p, Handler.general[Examples, Rest, A, A](pure)([X] => (op: Examples[X], k: X => A ! Rest) => op match
      case Examples.Load() =>
        val loaded = json("examples.json").map(_.map(Examples.of(_, lang)).filter(_.nonEmpty).toRight("none here"))
          .recover { case e => Left(Option(e.getMessage).getOrElse(e.toString)) }
        Async.fromFuture[Either[String, Vector[String]], Rest](loaded).flatMap(k)))

  /** a link by the browser's `fetch`, an HTML by its parser: neither runs a script of what is read */
  private def library[R[_], Rest[_], A](p: A ! R)(using Split[Library, R, Rest], In[Async, Rest]): A ! Rest =
    handle(p, Handler.general[Library, Rest, A, A](pure)([X] => (op: Library[X], k: X => A ! Rest) => op match
      case Library.Fetch(link) =>
        val got = dom.fetch(Library.source(link)).toFuture.flatMap(r =>
          if r.ok then r.text().toFuture.map(Right(_)) else Future.successful(Left(s"HTTP ${r.status}")))
          .recover { case e => Left(Option(e.getMessage).getOrElse(e.toString).take(200)) }
        Async.fromFuture[Either[String, String], Rest](got).flatMap(k)
      case Library.Parse(html) => k(tree(new dom.DOMParser().parseFromString(html, dom.MIMEType.`text/html`)
        .documentElement).getOrElse(Html.Text("")))
      case Library.Put(id, text) =>
        val put = texts.flatMap(c => if text.isEmpty then c.delete(at(id)).toFuture.map(_ => true)
          else c.put(at(id), new dom.Response(text)).toFuture.map(_ => true)).recover { case _ => false }
        Async.fromFuture[Boolean, Rest](put).flatMap(k)
      case Library.Get(id) =>
        val got = texts.flatMap(_.`match`(at(id)).toFuture).flatMap(r =>
          r.toOption.fold(Future.successful(Option.empty[String]))(_.text().toFuture.map(Option(_))))
          .recover { case _ => None }
        Async.fromFuture[Option[String], Rest](got).flatMap(k)))
  /** the texts of the books read, on the device; there is no such place where the page is not served by https */
  private def texts: Future[dom.Cache] =
    Future(dom.window.caches.get).flatMap(_.open("okay-teach-texts").toFuture)
  private def at(id: String) = s"./text/$id"
  private def tree(n: dom.Node): Option[Html] = n match
    case t: dom.Text => Some(Html.Text(t.data))
    case e: dom.Element => Some(Html.Element(e.nodeName.toLowerCase.split(':').last,
      e.attributes.values.map(a => a.name.toLowerCase -> a.value).toMap,
      (0 until e.childNodes.length).toVector.flatMap(i => tree(e.childNodes(i)))))
    case _ => None

  def main(args: Array[String]): Unit =
    val words = Words(dom.document.documentElement.getAttribute("lang"))
    val root = Option(dom.document.getElementById("app")).getOrElse(dom.document.body)
    val inLang = skin.copy(look = skin.look.copy(words = okay.faces.Words.of(words.lang)))
    val shown = for
      laws <- json("laws.json").map(_.fold(Vector.empty)(Formulas.fromJson))
      reader <- json("reader.json").map(_.flatMap(taught)).recover { case _ => None }
      app = App(Formulas(laws), words)
      page = ReaderInPage(reader, words.lang)
      _ <- Async.start(Laminar.run(root, inLang)(page.handler(examples(words.lang)(library(
        InThePage.kept("okay-teach-")(InThePage.clipboard(app.main[Browser]))))))).future
    yield ()
    shown.failed.foreach(e => dom.console.error(e.toString))
