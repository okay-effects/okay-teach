package okay.teach.sources

import java.nio.file.{Files, Path}

import okay.effects.json.Json
import okay.llm.{Ask, HttpBackend, Llm, Sampling}
import okay.scala3.*
import okay.teach.{Formula, Formulas}

/**
 * WHAT THE VARIABLES ARE CALLED in the page's languages (`Named.in`): `Names <laws.json>` asks the big model once a
 * language, with each variable's meaning beside its name, and writes the names into the file. Shown only: nothing is
 * computed by them. A list that lacks a line, or calls two variables of one law alike, is refused and the page keeps the
 * English there.
 */
object Names:
  private val tongue = Vector("pl" -> "Polish", "ru" -> "Russian", "uk" -> "Ukrainian")

  def task(laws: Vector[Formula], name: String): String =
    val vars = laws.flatMap(f => f.vars.map(v => s"${Formulas.label(f, v)} (${v.means}; ${f.about})"))
    s"""Say in $name what a school textbook calls each of these quantities: a short name in the nominative, in lower
       |case, without the letter and the unit. What sets a quantity apart stays in its name (net, final,
       |initial, average). Different quantities of one formula get different names.
       |
       |${vars.zipWithIndex.map((v, i) => s"${i + 1}. $v").mkString("\n")}
       |
       |Reply with the names only, one a line, numbered as the lines are.""".stripMargin

  /** the laws with their names in a language, or why the reply is not taken */
  def named(laws: Vector[Formula], lang: String, reply: String): Either[String, Vector[Formula]] =
    val numbered = raw"\s*(\d+)[.)]\s+(.+)".r
    val said = reply.linesIterator.collect { case numbered(n, t) => n.toInt -> t.trim.stripSuffix(".") }.toMap
    val from = laws.scanLeft(1)(_ + _.vars.size)
    val done = laws.zip(from).map((f, at) => f.copy(vars = f.vars.zipWithIndex.map((v, i) =>
      said.get(at + i).fold(v)(w => v.copy(in = v.in + (lang -> w))))))
    done.flatMap(f => f.vars.find(!_.in.contains(lang)).map(v => s"no name for ${f.name}/${v.name}")).headOption
      .orElse(done.find(f => f.vars.map(_.in(lang)).distinct.size < f.vars.size).map(f => s"two alike in ${f.name}"))
      .toLeft(done)

  def main(args: Array[String]): Unit = args match
    case Array(file) =>
      val path = Path.of(file)
      def env(k: String, or: String) = sys.env.getOrElse(k, or)
      val model = Kept(HttpBackend(env("TEACHER_URL", "http://127.0.0.1:8090/v1"),
        env("TEACHER_MODEL", "plain/mlx-community/Qwen4-35B-A3B-oQ4e-mtp")), path.resolveSibling("replies"))
      val read = Formulas.fromJson(Json.fromText(Files.readString(path)))
      val laws = tongue.foldLeft(read) { case (laws, (lang, name)) =>
        val message = Json.obj("role" -> Json.Str("user"), "content" -> Json.Str(task(read, name)))
        val reply = run(Llm.on(model)(Llm.complete[Llm](Ask(Vector(message), maxTokens = 1500,
          sampling = Sampling(temperature = Some(0.0)))))).reply.content
        named(laws, lang, reply).fold(why => { println(s"$lang refused: $why"); laws }, identity) }
      Files.writeString(path, Formulas.toJson(laws).render)
      laws.foreach(f => f.vars.foreach(v => println(s"${f.name}: ${Formulas.label(f, v)} = " +
        tongue.map((l, _) => v.in.getOrElse(l, "-")).mkString(" / "))))
    case _ => println("Names <laws.json>"); sys.exit(2)
