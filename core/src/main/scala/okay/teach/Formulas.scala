package okay.teach

import okay.calc.{Quantity, Units}
import okay.effects.json.Json
import okay.teach.equations.{Said, Step, Theory}

/** a variable of a law as its page will say it: its name there, what it is, its unit; `in`: what it is called in other
 * languages ("ru" -> "масса"); `usual`: its value when nobody says it ("9.81 m/s^2") */
final case class Named(name: String, means: String, unit: String, in: Map[String, String] = Map.empty,
    usual: Option[String] = None)
/** where a law was read: the page's address and its very words */
final case class Place(url: String, words: String)
/** A LAW READY FOR USE: its name, what it computes, its variables (the left first), its right side as text, where it
 * was read */
final case class Formula(name: String, about: String, vars: Vector[Named], right: String,
    from: Vector[Place] = Vector.empty)

/**
 * LAWS AS A READER'S DOMAIN (specs/links.md §5). A question about them has one meaning to choose, WHAT IS ASKED OF
 * WHICH LAW; the values follow: code finds the quantities the text says, and only those of a variable's dimension are
 * its options. So a small model reads, and never writes a number. What the text does not say is `not said`: the page asks.
 */
final class Formulas(val laws: Vector[Formula]):
  import Formulas.*

  private val theories: Map[String, Either[String, Theory]] = laws.map(f => f.name -> theory(f)).toMap

  /** every (law, variable) the law can be solved for */
  val finds: Vector[(Formula, Named)] =
    for f <- laws; t <- theories(f.name).toOption.toVector; v <- f.vars if t.laws.head.occurrences(v.name) == 1
      yield (f, v)

  /** the line a variable's value stands in: its label; two laws may call things of two dimensions by one: then the
   * law's name too */
  def key(f: Formula, v: Named): String =
    def dim(u: String) = Units.parse(u).map(_.dim)
    val said = label(f, v)
    val clash = laws.exists(g => g.vars.exists(w => label(g, w) == said && dim(w.unit) != dim(v.unit)))
    if clash then s"${words(f.name)}, $said" else said

  /** the holes of values, in their one order: laws share them */
  private lazy val keys = laws.flatMap(f => f.vars.map(v => (key(f, v), v.unit))).distinctBy(_._1)

  /** a meaning in the order its lines are asked: what is asked, and each value as the text says it */
  def meaning(f: Formula, asked: Named, said: Named => Option[String]): DomainSpec.Meaning =
    ("find" -> id(f, asked)) +: f.vars.filter(_.name != asked.name)
      .map(v => key(f, v) -> said(v).getOrElse(DomainSpec.notSaid)).sortBy((k, _) => keys.indexWhere(_._1 == k))

  def spec(name: String): DomainSpec =
    val shown = finds.map((f, v) => id(f, v) -> say(f, v)).toMap + (none -> "none of these")
    val holes = keys.map { (k, unit) =>
      val askedWith = finds.filter((f, v) => f.vars.exists(w => key(f, w) == k && w.name != v.name)).map(id)
      HoleSpec(k, HoleKind.Quantity(unit), Map("find" -> askedWith), notSaid = true) }
    DomainSpec(name, "You read a question into lines, one at a time, each line one of the options: what is asked and " +
      "from what, then the values the question says.",
      HoleSpec("find", HoleKind.Enum(finds.map(id) :+ none, shown)) +: holes, end = true,
      placed = true)

  /** what a reading comes to: computed by the law, with its steps; or what is still to be asked */
  def answer(meaning: DomainSpec.Meaning): Result =
    val chosen = meaning.toMap
    finds.find((f, v) => chosen.get("find").contains(id(f, v))).fold(Result.NoLaw) { (f, asked) =>
      val (missing, given_) = f.vars.filter(_.name != asked.name).partitionMap(v =>
        chosen.get(key(f, v)).filter(_ != DomainSpec.notSaid).flatMap(t => Said.in(t).headOption)
          .map(q => v.name -> q.quantity).toRight(v))
      // nobody says how strong gravity is: it is Earth's, and the answer says it was taken
      val (taken, open) = missing.partition(usual(_).nonEmpty)
      if open.nonEmpty then Result.Missing(f, asked, open)
      else theories(f.name).flatMap(_.solve(given_.toMap ++ taken.map(v => v.name -> usual(v).get), asked.name))
        .fold(Result.Cannot(f, _), (q, steps) => Result.Found(f, asked, q, steps, taken)) }

object Formulas:
  val none = "none"
  enum Result:
    case Found(law: Formula, asked: Named, value: Quantity, steps: Vector[Step], taken: Vector[Named] = Vector.empty)
    case Missing(law: Formula, asked: Named, vars: Vector[Named])
    case Cannot(law: Formula, why: String)
    case NoLaw

  val earth: Quantity = Quantity.parse("9.81 m/s^2").get
  def gravity(v: Named): Boolean =
    Units.parse(v.unit).exists(_.dim == earth.dim) && s"${v.name} ${v.means}".toLowerCase.contains("gravit")

  /** the value it has when nobody says it */
  def usual(v: Named): Option[Quantity] =
    v.usual.flatMap(Quantity.parse).orElse(Option.when(gravity(v))(earth))

  def id(f: Formula, v: Named): String = s"${f.name}/${v.name}"
  private def words(name: String) = name.replace('_', ' ').replace('-', ' ')
  /** what a variable is called to a reader: its name when it is made of words, else what it means (`pe_g`, `v_0`) */
  def label(f: Formula, v: Named): String =
    def of(w: Named) =
      if w.name.split("[_-]").forall(_.count(_.isLetter) > 2) then words(w.name)
      else w.means.replaceAll("\\s*[(,;:].*$", "").trim
    if f.vars.map(of).distinct.size == f.vars.size && of(v).nonEmpty then of(v) else words(v.name)
  /** its label in a language, where it has one */
  def label(f: Formula, v: Named, language: String): String = v.in.getOrElse(language, label(f, v))
  def say(f: Formula, v: Named): String =
    s"${label(f, v)} from ${f.vars.filter(_.name != v.name).map(label(f, _)).mkString(", ")}"

  def theory(f: Formula): Either[String, Theory] =
    Theory.parse((f.vars.map(v => s"variable ${v.name}: ${v.means.replaceAll("[\\[\\]\\n]", " ")} [${v.unit}]") :+
      s"law ${f.name}: ${f.vars.head.name} = ${f.right}").mkString("\n"))

  // THE JSON FORM: a page and a lesson read the laws a study left
  def toJson(laws: Vector[Formula]): Json = Json.Arr(laws.map(f => Json.obj("name" -> Json.Str(f.name),
    "about" -> Json.Str(f.about), "right" -> Json.Str(f.right), "vars" -> Json.Arr(f.vars.map(v => Json.obj(
      "name" -> Json.Str(v.name), "means" -> Json.Str(v.means), "unit" -> Json.Str(v.unit),
      "in" -> Json.obj(v.in.toVector.sorted.map((l, w) => l -> Json.Str(w))*)))),
    "from" -> Json.Arr(f.from.map(p => Json.obj("url" -> Json.Str(p.url), "words" -> Json.Str(p.words)))))))
  def fromJson(j: Json): Vector[Formula] = j.list.toVector.map(f => Formula(f("name").string, f("about").string,
    f("vars").list.toVector.map(v => Named(v("name").string, v("means").string, v("unit").string,
      v.field("in").fold(Map.empty)(_.record.map((l, w) => l -> w.string).toMap))), f("right").string,
    f.field("from").toVector.flatMap(_.list).map(p => Place(p("url").string, p("words").string))))
