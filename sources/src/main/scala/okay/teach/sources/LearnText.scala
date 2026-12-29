package okay.teach.sources

import java.nio.file.{Files, Path}

import okay.teach.{Learn, Learnt, SolverText}

/** `LearnText <text or link> ...`: each read by code alone (specs/solvers.md §3), as the page reads it: its solvers in
 * their language, and what was refused. A text is `Fetch`'s: `# heading` lines apart its passages */
object LearnText:
  def of(text: String, place: String): Learnt = Learn.from(Passages.of(text), place)

  def main(args: Array[String]): Unit = args.foreach { a =>
    val got = if a.startsWith("http") then Fetch(a).map(s => Learn.from(s.passages.map(p => p.heading -> p.text), a))
      else Right(of(Files.readString(Path.of(a)), a))
    got match
      case Left(why) => println(s"REFUSED $why")
      case Right(l) =>
        println(s"=== $a: ${l.proved.size} proved, ${l.fits.size} fit, ${l.refused.size} refused")
        println(SolverText.write(l.book))
        if sys.env.contains("REFUSED") then l.refused.foreach((w, y) => println(s"  - $y   <<$w>>")) }

/** a kept text into its passages */
object Passages:
  def of(text: String): Vector[(String, String)] =
    text.linesIterator.foldLeft(Vector("" -> ""))((ps, l) =>
      if l.startsWith("# ") then ps :+ (l.drop(2) -> "") else ps.init :+ (ps.last._1 -> s"${ps.last._2}$l\n"))
