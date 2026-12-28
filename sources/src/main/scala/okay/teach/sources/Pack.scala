package okay.teach.sources

import java.nio.file.{Files, Path}
import java.security.MessageDigest

import okay.effects.json.Json

/**
 * WHAT THE PAGE READS BESIDE IT (specs/links.md §6): `Pack <laws.json> <run dir> <out dir> [bar]` — the laws; and, when
 * the run has a taught reader, its adapter named by its content and `reader.json`: the domain it was taught in and the
 * bar. No bar given: none held when it was measured, and the page asks to check every reading.
 */
object Pack:
  def main(args: Array[String]): Unit = args.toList match
    case laws :: run :: out :: bar if bar.size <= 1 => write(Path.of(laws), Path.of(run), Path.of(out),
        bar.headOption.map(_.toDouble))
    case _ => println("Pack <laws.json> <run dir> <out dir> [bar]"); sys.exit(2)

  def write(laws: Path, run: Path, out: Path, bar: Option[Double]): Unit =
    Files.createDirectories(out)
    Files.write(out.resolve("laws.json"), Files.readAllBytes(laws))
    val adapter = run.resolve("adapter").resolve("reader.adapter.safetensors")
    if Files.exists(adapter) then
      val bytes = Files.readAllBytes(adapter)
      val hash = MessageDigest.getInstance("SHA-256").digest(bytes).take(6).map(b => f"${b & 0xff}%02x").mkString
      val name = s"reader-$hash.safetensors"
      Files.write(out.resolve(name), bytes)
      val spec = Json.fromText(Files.readString(run.resolve("spec.json")))
      Files.writeString(out.resolve("reader.json"), Json.obj((Vector("adapter" -> Json.Str(name), "spec" -> spec) ++
        bar.map(b => "bar" -> Json.Str(b.toString)))*).render)
      println(s"$name, ${bar.fold("no bar: every reading to be checked")(b => s"bar $b")}")
    else println("no reader taught: the page has the list alone")
