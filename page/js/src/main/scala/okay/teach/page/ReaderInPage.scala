package okay.teach.page

import okay.llm.compute.Compute
import okay.llm.qwen.{Safetensors, Tensors}
import okay.llm.qwen.web.Loader
import okay.llm.read.{Adapted, OnQwen, Read}
import okay.teach.{DomainSpec, Reader}
import okay.scala3.*
import okay.scala3.std.Async

import scala.concurrent.Future
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import scala.scalajs.js
import scala.scalajs.js.typedarray.TypedArrayBuffer
import org.scalajs.dom

/** what was taught, as `reader.json` beside the page says: the domain the reader was taught in, its adapter's
 * file, and the bar under which a reading is told as unsure */
final case class Taught(spec: DomainSpec, adapter: String, bar: Double)

/**
 * `QuestionReader` IN THE PAGE (specs/links.md §6), as okay-tax's: the released Qwen3-0.6B in parts as okay-desk's site
 * serves them (the same origin: a visitor of both fetches it once, the Cache API keeps it) and the domain's adapter
 * beside the page, on WebGPU, else WebGL2 — loaded on the first question, kept for the next.
 */
final class ReaderInPage(taught: Option[Taught], lang: String):
  val model = "https://okay-effects.github.io/okay-desk/model-full"
  /** named by its content: the device's cache keeps a file by its address */
  private val adapter = taught.fold("")(_.adapter)
  /** okay-desk's cache: the model's files kept under the same name are found by both pages */
  val cacheName = "okay-desk-model"

  /** the reader's own cache (its adapter) */
  val readerCache = "okay-teach-reader"

  /** THE LOADING SEEN (what `QuestionReader.Progress` answers): the last step, and the next one waited for — a step
   * delivered at most every 200 ms, or when the file changes; `None` once loaded or failed */
  private object watch:
    var ready = false
    private var last: Option[Loading] = None
    /** the step last delivered to the page: a newer one that came while the page drew is delivered at its next ask */
    private var delivered: Option[Loading] = None
    private var shown = 0.0
    private var waiting: Option[scala.concurrent.Promise[Option[Loading]]] = None
    private def give(p: scala.concurrent.Promise[Option[Loading]], l: Loading): Unit =
      shown = js.Date.now(); delivered = Some(l); waiting = None; p.trySuccess(Some(l))
    def update(l: Loading): Unit =
      val changed = last.forall(_.file != l.file)
      last = Some(l)
      if changed || js.Date.now() - shown > 200 then waiting.foreach(give(_, l))
    def finish(): Unit =
      ready = true
      waiting.foreach(_.trySuccess(None)); waiting = None
    def next(): Future[Option[Loading]] =
      if ready then Future.successful(None)
      else
        val p = scala.concurrent.Promise[Option[Loading]]()
        last.filter(l => !delivered.contains(l) && delivered.forall(_.file != l.file)) match
          case Some(l) => give(p, l)
          case None => waiting = Some(p)
        p.future

  /** THE FILES FETCHED BEFORE THE LOADER READS THEM (into the caches it reads), their bytes counted: the model's
   * config, tokenizer, weights' parts, the embedding's index and the blocks of the page's language, the adapter */
  private def warm(scripts: Vector[String]): Future[Unit] =
    def opened(name: String): Future[js.Dynamic] =
      js.Dynamic.global.caches.open(name).asInstanceOf[js.Promise[js.Dynamic]].toFuture
    def cachedSize(c: js.Dynamic, url: String): Future[Option[Double]] =
      c.`match`(url).asInstanceOf[js.Promise[js.Dynamic]].toFuture.flatMap { r =>
        if r == null || js.isUndefined(r) then Future.successful(None)
        else r.blob().asInstanceOf[js.Promise[js.Dynamic]].toFuture.map(b => Some(b.size.asInstanceOf[Double])) }
    def headSize(url: String): Future[Double] =
      dom.fetch(url, new dom.RequestInit { method = dom.HttpMethod.HEAD }).toFuture
        .map(r => Option(r.headers.get("content-length")).flatMap(_.toDoubleOption).getOrElse(0.0))
        .recover { case _ => 0.0 }
    for
      manifest <- dom.fetch(s"$model/manifest.json").toFuture.flatMap(_.text().toFuture)
      m = okay.effects.json.Json.fromText(manifest)
      parts = m.field("files").fold(Vector.empty[String])(_.list.map(_.string))
      blocks = m.field("embedding").fold(Map.empty[String, String])(_.record.map((k, v) => k -> v.string).toMap)
      index = m.field("index").fold("embed-index.bin")(_.string)
      files = (Vector("config.json", "tokenizer.json") ++ parts ++ Vector(index) ++ scripts.flatMap(blocks.get))
        .map(f => (f, s"$model/$f", cacheName)) :+ ("reader.adapter", adapter, readerCache)
      caches <- Future.sequence(Vector(cacheName, readerCache).map(n => opened(n).map(n -> _))).map(_.toMap)
      sizes <- Future.sequence(files.map((_, url, c) => cachedSize(caches(c), url).flatMap {
        case Some(s) => Future.successful((s, true))
        case None => headSize(url).map((_, false)) }))
      _ <-
        val total = sizes.map(_._1).sum
        var done = 0.0
        files.zip(sizes).foldLeft(Future.unit) { case (acc, ((name, url, c), (size, have))) =>
          acc.flatMap { _ =>
            if have then
              done += size; watch.update(Loading(name, done, total, fromDevice = true)); Future.unit
            else dom.fetch(url).toFuture.flatMap { r =>
              if !r.ok then Future.failed(IllegalStateException(s"$name: HTTP ${r.status}"))
              else
                val reader = r.body.getReader()
                val chunks = js.Array[js.Any]()
                def loop(): Future[Unit] = reader.read().toFuture.flatMap { s =>
                  if s.done then Future.unit
                  else
                    val chunk = s.value.asInstanceOf[js.typedarray.Uint8Array]
                    chunks.push(chunk); done += chunk.length
                    watch.update(Loading(name, done, math.max(total, done), fromDevice = false))
                    loop() }
                loop().flatMap { _ =>
                  val blob = js.Dynamic.newInstance(js.Dynamic.global.Blob)(chunks)
                  val kept = js.Dynamic.newInstance(js.Dynamic.global.Response)(blob)
                  caches(c).put(url, kept).asInstanceOf[js.Promise[Unit]].toFuture.recover { case _ => () } } } }
        }
    yield ()

  private var loaded: Option[Future[OnQwen]] = None
  private def on: Future[OnQwen] = loaded.getOrElse {
    val scripts = Vector("common", "latin-en") ++
      (if lang == "pl" then Vector("latin-rest") else if lang == "en" then Vector() else Vector("cyrillic"))
    watch.ready = false
    val made = for
      // the adapter first: without it nothing else is worth fetching (a page with no reader says so at once)
      _ <- if taught.isEmpty then Future.failed(IllegalStateException("no reader is taught yet")) else Future.unit
      bytes <- Loader.fetch(adapter, readerCache)
      _ <- warm(scripts).recover { case _ => () } // a warming that failed: the loader fetches as before
      _ = watch.update(Loading(Loading.prepare, 1, 1, fromDevice = true))
      // the page drawn before the model is placed: placing it holds the page's thread for seconds
      _ <- { val p = scala.concurrent.Promise[Unit](); js.timers.setTimeout(150)(p.success(())); p.future }
      (device, why) <- Loader.device(phone = false)
      // the CPU reads a goal in minutes (measured: 330 s a phrase): said, not done
      _ = if device.api == "CPU" then
        throw IllegalStateException(s"no GPU in this browser (${why.getOrElse("")}): it would take minutes")
      l <- Loader.load(model, device, why, cacheName = cacheName, scripts = scripts, adapt =
        (c: Compute, t: Tensors) =>
          val a = Adapted(c, t, new Safetensors(TypedArrayBuffer.wrap(bytes)))
          (a, a.tensors, () => a.releaseSources()))
    yield OnQwen(l.model, l.tokenizer, l.config.layers, l.ensure)
    // a load that failed is tried again at the next reading
    made.failed.foreach(_ => loaded = None)
    made.onComplete(_ => watch.finish())
    loaded = Some(made)
    made
  }

  def handler[R[_], Rest[_], A](p: A ! R)(using Split[QuestionReader, R, Rest], In[Async, Rest])
      : A ! Rest =
    handle(p, Handler.general[QuestionReader, Rest, A, A](pure)(
      [X] => (op: QuestionReader[X], k: X => A ! Rest) => op match
        case QuestionReader.Progress() =>
          if loaded.isEmpty then on
          Async.fromFuture[Option[Loading], Rest](watch.next()).flatMap(k)
        case QuestionReader.Read(question, of) =>
          val read = on.flatMap(q => Read.future(
              Reader.read[DomainSpec.Data, DomainSpec.Meaning, Async + Read](
                of.fold(taught.get.spec)(_.spec(taught.get.spec.name)).domain, Map.empty, question),
              q.handler))
            .map(r => r.meaning.map(Understood(_, of.isEmpty && r.margin >= taught.get.bar))
              .toRight("the question was not read"))
            .recover { case e => Left(Option(e.getMessage).getOrElse(e.toString).take(200)) }
          Async.fromFuture[Either[String, Understood], Rest](read).flatMap(k)))
