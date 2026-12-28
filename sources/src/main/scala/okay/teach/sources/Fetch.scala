package okay.teach.sources

import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.nio.file.{Files, Path}
import java.time.{Duration, LocalDate}

/** `Fetch <links.txt> <dir>`: every link read into `<dir>/<n>.txt`, a line said of each. Exit 1 when none gave
 * a text */
object Fetch:
  private lazy val client = HttpClient.newBuilder.followRedirects(HttpClient.Redirect.NORMAL)
    .connectTimeout(Duration.ofSeconds(20)).build()

  def apply(url: String, day: LocalDate = LocalDate.now): Either[String, Source] =
    scala.util.Try {
      val r = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
        .header("User-Agent", "Mozilla/5.0 (compatible; okay-teach)").header("Accept", "text/html,application/pdf,*/*")
        .build(), HttpResponse.BodyHandlers.ofByteArray())
      if r.statusCode != 200 then Left(s"$url: HTTP ${r.statusCode}")
      else
        val kind = r.headers.firstValue("content-type").orElse("")
        val page = if kind.contains("html") then String(r.body, "UTF-8") else ""
        Terms.forbids(page, h => Option(r.headers.firstValue(h).orElse(null))) match
          case Some(why) => Left(s"$url: its terms forbid language models: $why")
          case None => Source.read(url, kind, r.body, day)
    }.fold(e => Left(s"$url: ${e.getClass.getSimpleName}: ${e.getMessage}"), identity)

  private def lines(text: String) = text.linesIterator.map(_.trim).filter(l => l.nonEmpty && !l.startsWith("#")).toVector
  def links(text: String): Vector[String] = lines(text).filterNot(_.startsWith("-"))
  /** `- a = b * c`, as the report prints it: a law that stands and is left out all the same, by a person's word (a twin of another, one nobody would
   * ask so) */
  def left(text: String): Set[String] = lines(text).filter(_.startsWith("-")).map(_.drop(1).trim).toSet

  def main(args: Array[String]): Unit = args match
    case Array(list, dir) =>
      Files.createDirectories(Path.of(dir))
      val got = links(Files.readString(Path.of(list))).zipWithIndex.map { (url, i) =>
        val s = apply(url)
        s.foreach(x => Files.writeString(Path.of(dir, s"${i + 1}.txt"), x.text))
        println(s.fold("REFUSED " + _, x => s"$url: ${x.passages.size} passages, ${x.text.length} characters"))
        s }
      if got.forall(_.isLeft) then sys.exit(1)
    case _ => println("Fetch <links.txt> <dir>"); sys.exit(2)
