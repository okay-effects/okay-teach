package okay.teach.page

import okay.business.faces.Skin
import okay.business.laminar.Laminar
import okay.business.model.Ui
import okay.effects.json.Json
import okay.scala3.*
import okay.scala3.std.*
import okay.teach.{DomainSpec, Formulas}
import org.scalajs.dom

import scala.concurrent.Future
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue

/** the page: `laws.json` (what it can compute) and `reader.json` (the taught reader, if there is one) read beside it */
object InTheBrowser:
  type Browser[X] = (Async + Ui + QuestionReader + Examples)[X]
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

  def main(args: Array[String]): Unit =
    val words = Words(dom.document.documentElement.getAttribute("lang"))
    val root = Option(dom.document.getElementById("app")).getOrElse(dom.document.body)
    val inLang = skin.copy(look = skin.look.copy(words = okay.faces.Words.of(words.lang)))
    val shown = for
      laws <- json("laws.json").map(_.fold(Vector.empty)(Formulas.fromJson))
      reader <- json("reader.json").map(_.flatMap(taught)).recover { case _ => None }
      app = App(Formulas(laws), words)
      page = ReaderInPage(reader, words.lang)
      _ <- Async.start(Laminar.run(root, inLang)(page.handler(examples(words.lang)(app.main[Browser])))).future
    yield ()
    shown.failed.foreach(e => dom.console.error(e.toString))
