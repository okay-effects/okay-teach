package okay.teach

import okay.calc.{Quantity, Units}
import okay.effects.json.Json
import okay.teach.equations.{Said, Step, Theory}

/** a variable of a law as its page will say it: its name there, what it is, its unit */
final case class Named(name: String, means: String, unit: String)
/** A LAW READY FOR USE: its name, what it computes, its variables (the left first), its right side as text */
final case class Formula(name: String, about: String, vars: Vector[Named], right: String)

/**
 * LAWS AS A READER'S DOMAIN (specs/links.md §5). A question about them has one meaning to choose, WHAT IS ASKED OF WHICH
 * LAW; the values follow: code finds the quantities the text says, and only those of a variable's dimension are its
 * options. So a small model reads, and never writes a number. What the text does not say is `not said`: the page asks.
 */
final class Formulas(val laws: Vector[Formula]):
  import Formulas.*

  private val theories: Map[String, Either[String, Theory]] = laws.map(f => f.name -> theory(f)).toMap

  /** every (law, variable) the law can be solved for */
  val finds: Vector[(Formula, Named)] =
    for f <- laws; t <- theories(f.name).toOption.toVector; v <- f.vars if t.laws.head.occurrences(v.name) == 1
      yield (f, v)

  /** two laws may call things of two dimensions by one name: then the hole has the law's name too */
  private def key(f: Formula, v: Named): String =
    def dim(u: String) = Units.parse(u).map(_.dim)
    val clash = laws.exists(_.vars.exists(w => w.name == v.name && dim(w.unit) != dim(v.unit)))
    if clash then s"${f.name}.${v.name}" else v.name

  def spec(name: String): DomainSpec =
    val shown = finds.map((f, v) => id(f, v) -> say(f, v)).toMap + (none -> "none of these")
    val keys = laws.flatMap(f => f.vars.map(v => (key(f, v), v.unit))).distinctBy(_._1)
    val holes = keys.map { (k, unit) =>
      val askedWith = finds.filter((f, v) => f.vars.exists(w => key(f, w) == k && w.name != v.name)).map(id)
      HoleSpec(k, HoleKind.Quantity(unit), Map("find" -> askedWith), notSaid = true) }
    DomainSpec(name, "You read a question into lines, one at a time, each line one of the options: what is asked and from " +
      "what, then the values the question says.", HoleSpec("find", HoleKind.Enum(finds.map(id) :+ none, shown)) +: holes,
      end = true)

  /** what a reading comes to: computed by the law, with its steps; or what is still to be asked */
  def answer(meaning: DomainSpec.Meaning): Result =
    val chosen = meaning.toMap
    finds.find((f, v) => chosen.get("find").contains(id(f, v))).fold(Result.NoLaw) { (f, asked) =>
      val (missing, given_) = f.vars.filter(_.name != asked.name).partitionMap(v =>
        chosen.get(key(f, v)).filter(_ != DomainSpec.notSaid).flatMap(t => Said.in(t).headOption)
          .map(q => v.name -> q.quantity).toRight(v))
      if missing.nonEmpty then Result.Missing(f, asked, missing)
      else theories(f.name).flatMap(_.solve(given_.toMap, asked.name))
        .fold(Result.Cannot(f, _), (q, steps) => Result.Found(f, asked, q, steps)) }

object Formulas:
  val none = "none"
  enum Result:
    case Found(law: Formula, asked: Named, value: Quantity, steps: Vector[Step])
    case Missing(law: Formula, asked: Named, vars: Vector[Named])
    case Cannot(law: Formula, why: String)
    case NoLaw

  private def id(f: Formula, v: Named): String = s"${f.name}/${v.name}"
  private def words(name: String) = name.replace('_', ' ').replace('-', ' ')
  private def say(f: Formula, v: Named): String =
    s"${words(v.name)} from ${f.vars.filter(_.name != v.name).map(w => words(w.name)).mkString(", ")}"

  def theory(f: Formula): Either[String, Theory] =
    Theory.parse((f.vars.map(v => s"variable ${v.name}: ${v.means.replaceAll("[\\[\\]\\n]", " ")} [${v.unit}]") :+
      s"law ${f.name}: ${f.vars.head.name} = ${f.right}").mkString("\n"))

  // THE JSON FORM: a page and a lesson read the laws a study left
  def toJson(laws: Vector[Formula]): Json = Json.Arr(laws.map(f => Json.obj("name" -> Json.Str(f.name),
    "about" -> Json.Str(f.about), "right" -> Json.Str(f.right), "vars" -> Json.Arr(f.vars.map(v => Json.obj(
      "name" -> Json.Str(v.name), "means" -> Json.Str(v.means), "unit" -> Json.Str(v.unit)))))))
  def fromJson(j: Json): Vector[Formula] = j.list.toVector.map(f => Formula(f("name").string, f("about").string,
    f("vars").list.toVector.map(v => Named(v("name").string, v("means").string, v("unit").string)), f("right").string))
