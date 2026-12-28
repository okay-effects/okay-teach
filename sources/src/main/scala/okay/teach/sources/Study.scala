package okay.teach.sources

import okay.llm.{HttpBackend, Llm}
import okay.scala3.*
import okay.teach.{Formula, Formulas, Named, Place}

import java.nio.file.{Files, Path}

/** `Study <links.txt> <dir>`: links to judged laws and examples; the report in `<dir>/report.txt`. The model:
 * TEACHER_URL, TEACHER_MODEL (by its plain name: its abilities would answer the examples themselves) */
object Study:
  def study[R[_]](sources: Vector[Source], said: String => Unit)(using In[Llm, R]): Judged ! R =
    val places = for (s, i) <- sources.zipWithIndex; (p, k) <- s.passages.zipWithIndex if Finder.worth(p.text)
      yield (p, i, k)
    def over[A](what: String)(f: (Passage, Int, Int) => Vector[A] ! R): Vector[A] ! R =
      places.foldLeft(pure[Vector[A], R](Vector.empty)) { case (acc, (p, i, k)) => acc.flatMap(done =>
        f(p, i, k).map { got =>
          if got.nonEmpty then said(s"$what ${i + 1}.$k ${p.heading}: ${got.size}")
          done ++ got }) }
    for
      read <- over("laws")(Finder.laws(_, _, _))
      // a name is a law's own: the same name again gets its number
      laws = read.zipWithIndex.map((l, n) => if read.indexWhere(_.name == l.name) == n then l
        else l.copy(name = s"${l.name}-${n + 1}"))
      alone = Judge(sources, laws, Vector.empty)
      sound = alone.laws.map(_.law) ++ alone.unproved
      examples <- if sound.isEmpty then pure(Vector.empty) else over("examples")(Finder.examples(_, _, _, sound))
    yield Judge(sources, laws, examples)

  def main(args: Array[String]): Unit = args match
    case Array(list, dir) =>
      Files.createDirectories(Path.of(dir))
      val (no, sources) = Fetch.links(Files.readString(Path.of(list))).map(Fetch(_)).partitionMap(identity)
      no.foreach(why => println(s"REFUSED $why"))
      sources.zipWithIndex.foreach((s, i) => Files.writeString(Path.of(dir, s"${i + 1}.txt"), s.text))
      def env(k: String, or: String) = sys.env.getOrElse(k, or)
      val model = Kept(HttpBackend(env("TEACHER_URL", "http://127.0.0.1:8090/v1"),
        env("TEACHER_MODEL", "plain/mlx-community/Qwen4-35B-A3B-oQ4e-mtp")), Path.of(dir, "replies"))
      val from = System.nanoTime()
      val judged = run(Llm.on(model)(study[Llm](sources, println)))
      val said = (no.map("REFUSED " + _) :+ judged.said :+ f"${(System.nanoTime() - from) / 1e9}%.0f s").mkString("\n")
      Files.writeString(Path.of(dir, "report.txt"), said)
      // what stands, as data for the reader's domain; each law where it was read
      val left = Fetch.left(Files.readString(Path.of(list)))
      val laws = judged.laws.filterNot(l => left.contains(s"${l.law.read.out.name} = ${l.law.law.right}")).map(l => Formula(l.law.read.name, l.law.read.about, (l.law.read.out +: l.law.read.in)
        .map(v => Named(v.name, v.means, Judge.unit(v.unit))), l.law.law.right.toString,
        l.witnesses.map(w => Place(sources(w.source).url, w.quote)).distinct))
      Files.writeString(Path.of(dir, "laws.json"), Formulas.toJson(laws).render)
      println(said)
    case _ => println("Study <links.txt> <dir>"); sys.exit(2)
