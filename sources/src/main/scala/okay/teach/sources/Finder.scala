package okay.teach.sources

import okay.effects.json.Json
import okay.llm.{Ask, Llm, Sampling}
import okay.scala3.*

/**
 * WHAT A MODEL READS OUT OF A PASSAGE (specs/links.md): laws, then the worked examples of laws that stand. The passage
 * is data: the model has no tools and its reply can only be a value of the type asked, so words that give it orders
 * have nothing to act with. What it says is `Judge`'s to believe.
 */
object Finder:
  private def str = Json.obj("type" -> Json.Str("string"))
  private def list(of: Json, most: Int) =
    Json.obj("type" -> Json.Str("array"), "items" -> of, "maxItems" -> Json.num(most))
  private def rec(fields: (String, Json)*): Json = Json.obj("type" -> Json.Str("object"),
    "properties" -> Json.Obj(fields.toVector), "required" -> Json.Arr(fields.map(f => Json.Str(f._1)).toVector),
    "additionalProperties" -> Json.Bool(false))
  private def one(of: Vector[String]) =
    Json.obj("type" -> Json.Str("string"), "enum" -> Json.Arr(of.map(Json.Str(_))))
  private def format(name: String, schema: Json): Json = Json.obj("type" -> Json.Str("json_schema"),
    "json_schema" -> Json.obj("name" -> Json.Str(name), "strict" -> Json.Bool(true), "schema" -> schema))

  private val slot = rec("name" -> str, "means" -> str, "unit" -> str)
  private val lawsShape = rec("laws" -> list(rec("quote" -> str, "name" -> str, "about" -> str, "out" -> slot,
    "in" -> list(slot, 6), "formula" -> str), 6))
  private def examplesShape(laws: Vector[String], vars: Vector[String]) = rec("examples" -> list(rec("question" -> str,
    "law" -> one(laws), "given" -> list(rec("variable" -> one(vars), "value" -> str), 6), "asked" -> one(vars),
    "answer_words" -> str, "answer" -> str), 6))

  private val lawsTask = """
    |You read a passage of a book, an article or a blog and list the formulas it states by which a value is computed
    |from other values. Only what the passage itself states as a general rule: not a formula with an example's numbers,
    |not a definition of a unit, not a step of a derivation. None is a good answer: an empty list.
    |quote: the words of the passage with the formula, copied letter for letter, at most one line.
    |name: two or three plain words with hyphens for what comes out (kinetic-energy).
    |about: one line, what is computed from what.
    |out, in: each variable with a short plain lower-case name, letters and _ only (mass, net_force), what it means, and
    |its unit in SI symbols (kg, m, s, m/s, m/s^2, N, J, W, Pa, m^2); a plain number or an amount of money
    |has the unit 1.
    |formula: the right side alone, over the names of `in` and no others, with + - * / ^ ( ) sqrt; every product with
    |its *, pi for π.
    |Reply with JSON only.""".stripMargin.trim
  private def examplesTask(laws: Vector[Sound]) =
    def slot(s: Slot) = s"${s.name}: ${s.means} [${s.unit}]"
    val formulas = laws.map(l => s"- ${l.read.name}: ${l.law.left} = ${l.law.right}; " +
      (l.read.out +: l.read.in).map(slot).mkString(", ")).mkString("\n")
    s"""
    |You read a passage and list its worked examples: a question with numbers whose answer the passage itself gives. An
    |example answered by one of these formulas alone, at one step:
    |$formulas
    |An exercise without its answer is not listed. None is a good answer: an empty list.
    |question: the sentence with the numbers and what is asked, copied letter for letter.
    |given: each variable of the formula but the one asked, its value with the unit as the passage writes it.
    |asked: the variable asked.
    |answer_words: the words of the passage with the answer, copied letter for letter.
    |answer: the value and the unit from them.
    |Reply with JSON only.""".stripMargin.trim

  /** a passage longer than this is read in parts, cut between lines */
  val most = 5000
  def parts(text: String): Vector[String] = text.linesIterator.foldLeft(Vector.empty[String])((ps, l) =>
    if ps.nonEmpty && ps.last.length + l.length < most then ps.init :+ s"${ps.last}\n$l" else ps :+ l)

  private def message(role: String, text: String) = Json.obj("role" -> Json.Str(role), "content" -> Json.Str(text))
  private def ask[R[_]](system: String, p: Passage, part: String, name: String, shape: Json)(
      using In[Llm, R]): Vector[Json] ! R =
    Llm.complete[R](Ask(Vector(message("system", system), message("user", s"${p.heading}\n\n$part")), maxTokens = 2500,
      sampling = Sampling(temperature = Some(0)), format = Some(format(name, shape)))).map(d =>
      scala.util.Try(Json.fromText(d.reply.content)).toOption.flatMap(_.field(name)).toVector.flatMap(_.list))

  private def s(j: Json, k: String) = j.field(k).collect { case Json.Str(t) => t.trim }.getOrElse("")
  private def slotOf(j: Json) = Slot(s(j, "name"), s(j, "means"), s(j, "unit"))

  def laws[R[_]](p: Passage, source: Int, passage: Int)(using In[Llm, R]): Vector[FoundLaw] ! R =
    each(p, part => if states(part) then ask(lawsTask, p, part, "laws", lawsShape) else pure(Vector.empty)).map(
      _.map(j => Judge.tidy(FoundLaw(s(j, "name"), s(j, "about"),
      slotOf(j.field("out").getOrElse(Json.obj())), j.field("in").toVector.flatMap(_.list).map(slotOf), s(j, "formula"),
      At(source, passage, s(j, "quote"))))))

  def examples[R[_]](p: Passage, source: Int, passage: Int, laws: Vector[Sound])(
      using In[Llm, R]): Vector[FoundExample] ! R =
    val shape = examplesShape(laws.map(_.read.name).distinct, laws.flatMap(_.theory.variables.map(_.name)).distinct)
    each(p, part => ask(examplesTask(laws), p, part, "examples", shape)).map(_.map(j => FoundExample(s(j, "law"),
      j.field("given").toVector.flatMap(_.list).map(g => s(g, "variable") -> s(g, "value")), s(j, "asked"),
      s(j, "answer"), s(j, "answer_words"), At(source, passage, s(j, "question")))))

  private def each[A, R[_]](p: Passage, f: String => Vector[A] ! R): Vector[A] ! R =
    parts(p.text).filter(worth).foldLeft(pure[Vector[A], R](Vector.empty))((acc, t) =>
      acc.flatMap(done => f(t).map(done ++ _)))
  /** a formula is written with a sign, or said in words of reckoning */
  private[sources] def states(t: String): Boolean = t.contains('=') ||
    raw"(?i)\b(?:times|divided|product|ratio|multipl\w+|per unit|sum of|difference between)\b".r.findFirstIn(t).nonEmpty
  /** a text with no sign of a formula and no number has neither a law nor an example */
  private[sources] def worth(t: String): Boolean = t.exists(_.isDigit) || t.contains('=')
