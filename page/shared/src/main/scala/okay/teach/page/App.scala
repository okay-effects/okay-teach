package okay.teach.page

import okay.business.model.{Button, Column, Field, Form, Part, Screen, Table, Ui}
import okay.business.scala3.*
import okay.calc.{Quantity, Units}
import okay.teach.{DomainSpec, Formula, Formulas, Named}
import okay.teach.equations.Said

/**
 * THE PAGE OF ANY LAWS (specs/links.md §6). A question in one's own words is read by the taught model into what is
 * asked and the values said; the law computes; what was not said is asked for. How it was understood always stands
 * beside the answer, and the law with the very words and the address it was read at. With no model the same is chosen
 * from a list.
 */
final class App(laws: Formulas, w: Words):
  private type Meaning = DomainSpec.Meaning
  private final case class Find(law: Formula, asked: Named):
    def label: String = Formulas.label(law, asked, w.lang)
    def given_ : Vector[Named] = law.vars.filter(_.name != asked.name)
    def from: String = given_.map(Formulas.label(law, _, w.lang)).mkString(", ")
  private val finds = laws.finds.map(Find(_, _))

  def main[R[_]](using In[Ui, R], In[QuestionReader, R]): Unit ! R =
    val f = Form(Tuple1(Field.text(w.question)))
    val can = w.can(finds.map(_.label).distinct.mkString(", "))
    show(Screen[Option[String]](w.title)(Part.text(w.lead), Part.text(can), f)(
      Button.submit(w.ask, f)(q => Some(q._1)), Button(w.all)(None))).flatMap {
      case Some(q) => asked(q)
      case None => listed(Vector.empty) }

  /** ALL THAT CAN BE COMPUTED, chosen by hand: the page with no model, and where a question of no law here leads */
  private def listed[R[_]](notes: Vector[Part])(using In[Ui, R], In[QuestionReader, R]): Unit ! R =
    def id(x: Find) = Formulas.id(x.law, x.asked)
    // each row's name is its button: one press, as a list on a phone is used
    val list = Table(finds.toList)(Column.slot(w.find)(id), Column.text(w.from)(_.from)).keyedBy(id)
    show(Screen[Option[Find]](w.all)((notes :+ list)*)((finds.map(x => Button(x.label)(Option(x)).at(id(x))) :+
      Button(w.again)(None))*)).flatMap {
      case None => main[R]
      case Some(x) => settle(laws.meaning(x.law, x.asked, _ => None), sure = true) }

  private def bar(l: Loading): Part =
    import Part.Shape
    val (width, height) = (720.0, 28.0)
    Part.picture(width.toInt, height.toInt, f"${l.fraction * 100}%.0f%%")(Shape.Box(0, 4, width, 20, "axis", ""),
      Shape.Box(0, 4, math.max(2.0, width * l.fraction), 20, "plan", ""))

  private def asked[R[_]](q: String)(using In[Ui, R], In[QuestionReader, R]): Unit ! R =
    def loading: Unit ! R = QuestionReader.progress[R].flatMap {
      case None => pure(())
      case Some(l) =>
        val step = if l.file == Loading.prepare then w.placing
          else w.megabytes((l.done / 1048576).toLong, (l.total / 1048576).toLong)
        working[R](w.title)(Part.text(w.loading), bar(l), Part.text(step)).flatMap(_ => loading) }
    loading.flatMap(_ => working[R](w.title)(Part.text(w.reading))).flatMap(_ => QuestionReader.read[R](q)).flatMap {
      case Left(why) => listed(Vector(Part.warning(w.failed(why))))
      case Right(u) => settle(u.meaning, u.sure) }

  /** computed, or what is missing asked for first */
  private def settle[R[_]](meaning: Meaning, sure: Boolean)(using In[Ui, R], In[QuestionReader, R]): Unit ! R =
    laws.answer(meaning) match
      case Formulas.Result.NoLaw => listed(Vector(Part.warning(w.none)))
      case Formulas.Result.Cannot(law, why) => listed(Vector(Part.problem(w.cannot(s"${law.name}: $why"))))
      case Formulas.Result.Missing(law, asked, vars) => missing(Find(law, asked), meaning, vars, sure)
      case Formulas.Result.Found(law, asked, value, steps, taken) =>
        val x = Find(law, asked)
        val notes = Option.when(!sure)(Part.warning(w.doubt)).toVector ++
          taken.map(v => Part.info(w.taken(Formulas.label(law, v, w.lang))))
        val computed = steps.map(s => s"${s.found} = ${s.by} = ${App.shown(asked, value)}")
        // the law as it was read, where the answer took it solved for another variable
        val solved = Option.when(asked.name != law.vars.head.name)(
          Part.text(s"${law.vars.head.name} = ${law.right}")).toVector
        val read = law.from.map(_.url).distinct.flatMap(u =>
          law.from.filter(_.url == u).map(p => Part.text(s"«${p.words}»")) :+ Part.link(App.credit(u), u))
        show(Screen[Boolean](s"${x.label}: ${App.shown(asked, value)}")((notes ++ Vector(understood(x, meaning),
          Part.section(w.how)((solved ++ computed.map(Part.text))*)) ++
          Option.when(read.nonEmpty)(Part.section(w.readAt)(read*)))*)(
          Button(w.again)(true), Button(w.wrong)(false))).flatMap(_ => main[R])

  private def understood(x: Find, meaning: Meaning): Part =
    val said = meaning.toMap
    Part.section(w.understood)(Part.details(((w.find -> x.label) +: x.given_.flatMap(v =>
      said.get(laws.key(x.law, v)).filter(_ != DomainSpec.notSaid).map(Formulas.label(x.law, v, w.lang) -> _)))*))

  private def missing[R[_]](x: Find, meaning: Meaning, vars: Vector[Named], sure: Boolean)(
      using In[Ui, R], In[QuestionReader, R]): Unit ! R =
    // each field checked alone: what was written well stays when another is refused
    val f = Form.list(vars.toList.map(v => Field.text(s"${Formulas.label(x.law, v, w.lang)}, ${App.pretty(v.unit)}")
      .check(w.badValue)(App.value(v, _).nonEmpty)))
    show(Screen[Option[List[String]]](w.needed)((Option.when(!sure)(Part.warning(w.doubt)).toVector ++
      Vector(understood(x, meaning), Part.text(w.neededLead), f))*)(
      Button.submit(w.compute, f)(Some(_)), Button(w.again)(None))).flatMap {
      case None => main[R]
      case Some(ts) =>
        val now = vars.zip(ts).flatMap((v, t) => App.value(v, t).map(laws.key(x.law, v) -> _)).toMap
        settle(meaning.map((k, v) => k -> now.getOrElse(k, v)), sure = true) }

object App:
  /** a source's address, with its licence where the quotes stand under one that asks to be named */
  def credit(url: String): String =
    val open = Vector("wikipedia.org", "wikibooks.org", "wikiversity.org")
    if open.exists(h => url.contains(h + "/")) then s"$url (CC BY-SA 4.0)" else url

  /** what a person typed for a variable, in words `Said` reads; a bare number is in the variable's own unit */
  def value(v: Named, typed: String): Option[String] =
    def fits(t: String) = Units.parse(v.unit).flatMap(u => Said.in(t) match
      case Vector(one) if one.quantity.dim == u.dim => Some(one.words)
      case _ => None)
    fits(typed).orElse(fits(s"$typed ${v.unit}"))

  def pretty(unit: String): String = unit.replace("^2", "²").replace("^3", "³").replace("*", "·")
  private def in(q: Quantity, unit: String): Option[String] =
    Units.parse(unit).flatMap(q.in).map(x => s"${x.show(4)}${if unit == "1" then "" else s" ${pretty(unit)}"}")
  /** a value in the variable's unit, and in the one people use beside it */
  def shown(v: Named, q: Quantity): String =
    val size = q.value.toBigDecimal.abs
    val also = v.unit match
      case "m/s" => Some("km/h")
      case "s" if size >= 3600 => Some("h")
      case "s" if size >= 120 => Some("min")
      case "m" if size >= 1000 => Some("km")
      case "J" if size >= 10000 => Some("kJ")
      case "Pa" if size >= 10000 => Some("kPa")
      case _ => None
    in(q, v.unit).getOrElse(q.value.show(4)) + also.flatMap(in(q, _)).fold("")(a => s" ($a)")
