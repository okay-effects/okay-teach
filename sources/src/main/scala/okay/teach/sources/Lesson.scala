package okay.teach.sources

import okay.effects.json.Json
import okay.llm.{HttpBackend, Llm}
import okay.scala3.*
import okay.teach.{Case, DomainSpec, Formulas, Quiz}

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*

/** `Lesson <laws.json> <n> <dir>`: the reader's domain (`<dir>/spec.json`) and `n` questions a language of everything the
 * laws can be asked (`<dir>/cases.jsonl`), as `okay-teach train` and `read` take them. The writer: TEACHER_URL,
 * WRITER_MODEL; its replies are kept */
object Lesson:
  val languages = Vector("en", "pl", "ru", "uk")

  def questions[R[_]](laws: Formulas, n: Int, said: String => Unit)(using In[Llm, R]): Quiz.Written ! R =
    val jobs = for ((f, v), i) <- laws.finds.zipWithIndex; (l, k) <- languages.zipWithIndex yield (f, v, l, i * 10L + k)
    val none = pure[Quiz.Written, R](Quiz.Written(Vector.empty, Vector.empty))
    def add(a: Quiz.Written, b: Quiz.Written) = Quiz.Written(a.kept ++ b.kept, a.refused ++ b.refused)
    val asked = jobs.foldLeft(none) { case (acc, (f, v, l, seed)) => acc.flatMap(done =>
      Quiz.write(laws, Quiz.draw(f, v, n, seed), l, seed).map { w =>
        said(s"$l ${Formulas.id(f, v)}: kept ${w.kept.size}, refused ${w.refused.size}"); add(done, w) }) }
    // of nothing the laws answer: three kinds, each as many as two of their questions
    languages.zipWithIndex.foldLeft(asked) { case (acc, (l, k)) => acc.flatMap(done =>
      Quiz.others(laws, 2 * n, l, 2000L + k).map { w =>
        said(s"$l none: kept ${w.kept.size}, refused ${w.refused.size}"); add(done, w) }) }

  def json(c: Case[DomainSpec.Meaning], spec: DomainSpec): String =
    Json.obj("language" -> Json.Str(c.language), "text" -> Json.Str(c.text),
      "meant" -> Json.Str(spec.domain.space.say(Map.empty, c.meant, "en"))).render

  def main(args: Array[String]): Unit = args match
    case Array(file, n, dir) =>
      val laws = Formulas(Formulas.fromJson(Json.fromText(Files.readString(Path.of(file)))))
      val out = Files.createDirectories(Path.of(dir))
      val spec = laws.spec(out.getFileName.toString)
      Files.writeString(out.resolve("spec.json"), DomainSpec.toJson(spec).render)
      // `okay-teach` lists a spec's meanings: here one of each find, nothing said
      val asked = laws.finds.map((f, v) => laws.meaning(f, v, _ => None)) :+ Vector("find" -> Formulas.none)
      Files.write(out.resolve("spec.meanings.txt"), asked.map(spec.domain.space.say(Map.empty, _, "en")).asJava)
      laws.finds.foreach((f, v) => println(DomainSpec.line(spec, "find", Formulas.id(f, v))))
      if n.toInt > 0 then
        def env(k: String, or: String) = sys.env.getOrElse(k, or)
        val model = Kept(HttpBackend(env("TEACHER_URL", "http://127.0.0.1:8090/v1"),
          env("WRITER_MODEL", "plain/mlx-community/Qwen4-35B-A3B-oQ4e-mtp")), out.resolve("replies"))
        val w = run(Llm.on(model)(questions[Llm](laws, n.toInt, println)))
        Files.write(out.resolve("cases.jsonl"), w.kept.map(json(_, spec)).asJava)
        Files.write(out.resolve("refused.txt"), w.refused.map((t, why) => s"$why\t$t").asJava)
        println(s"kept ${w.kept.size}, refused ${w.refused.size}")
    case _ => println("Lesson <laws.json> <questions a language> <dir>"); sys.exit(2)
