package okay.teach.page

import okay.business.model.{Button, Clipboard, Column, Field, Form, Part, Screen, Settings, Table, Ui}
import okay.business.scala3.*
import okay.calc.{Dim, Expr, Quantity, Units}
import okay.teach.{DomainSpec, Formula, Formulas, Named, Shelf}
import okay.teach.equations.Said

/** what is pressed on the first screen */
private enum Start:
  case Ask(question: String)
  case Open(book: Kept)
  case All, Try, Learn

/**
 * THE PAGE OF ANY LAWS (specs/links.md §6). A question in one's own words is read by the taught model into what is
 * asked and the values said; the law computes; what was not said is asked for. How it was understood always stands
 * beside the answer, and the law with the very words and the address it was read at. With no model the same is chosen
 * from a list. In a book that was read (`Books`) the same is done with its laws, and every way back leads to the book.
 */
final class App(laws: Formulas, w: Words, shelf: Option[Shelf] = None):
  private type Meaning = DomainSpec.Meaning
  private final case class Find(law: Formula, asked: Named):
    def label: String = Formulas.label(law, asked, w.lang)
    def given_ : Vector[Named] = law.vars.filter(_.name != asked.name)
    def from: String = given_.map(Formulas.label(law, _, w.lang)).mkString(", ")
  private val finds = laws.finds.map(Find(_, _))

  def main[R[_]](using In[Ui, R], In[QuestionReader, R], In[Examples, R], In[Library, R], In[Settings, R],
      In[Clipboard, R]): Unit ! R =
    val f = Form(Tuple1(Field.longText(w.question).keyed(App.question)))
    val can = w.can(finds.map(_.label).distinct.mkString(", "))
    val books = Books(w)
    books.kept[R].flatMap { kept =>
      val mine = Option.when(kept.nonEmpty)(Part.section(w.books)(books.list(kept))).toVector
      show(Screen[Start](w.title)((Vector(Part.text(w.lead), Part.text(can), f) ++ mine)*)(
        (List(Button.submit(w.ask, f)(q => Start.Ask(App.line(q._1))),
          Button(w.all)(Start.All), Button(w.examples)(Start.Try), Button(w.learn)(Start.Learn)) ++
          kept.map(k => Button(k.title)(Start.Open(k)).at(books.id(k))))*)) }.flatMap {
      case Start.Ask(q) => asked(q, tried = false).flatMap(_ => main[R])
      case Start.All => listed(Vector.empty).flatMap(_ => main[R])
      case Start.Try => examples.flatMap(_ => main[R])
      case Start.Learn => books.learn[R].flatMap(_ => main[R])
      case Start.Open(k) => books.open[R](k).flatMap(_ => main[R]) }

  /** QUESTIONS TO TRY, each with its button; loaded when somebody wants them */
  private def examples[R[_]](using In[Ui, R], In[QuestionReader, R], In[Examples, R]): Unit ! R =
    working[R](w.examples)(Part.text(w.examplesLoading)).flatMap(_ => Examples.load[R]).flatMap {
      case Left(why) => show(Screen[Unit](w.examples)(Part.warning(w.examplesFailed(why)))(Button(w.again)(())))
        .flatMap(_ => pure[Unit, R](()))
      case Right(qs) =>
        val rows = qs.zipWithIndex.toList
        def id(i: Int) = s"example-$i"
        val list = Table(rows)(Column.text(w.question)(_._1), Column.slot("")(x => id(x._2))).keyedBy(x => id(x._2))
        show(Screen[Option[String]](w.examples)(list)((rows.map((q, i) => Button(w.solve)(Option(q)).at(id(i))) :+
          Button(w.again)(None))*)).flatMap {
          case None => pure(())
          case Some(q) => asked(q, tried = true) } }

  /** one value of one law, the rest asked for */
  private[page] def compute[R[_]](law: String, asked: String, words: String = "")(
      using In[Ui, R], In[QuestionReader, R], In[Examples, R]): Unit ! R =
    finds.find(x => x.law.name == law && x.asked.name == asked)
      .fold(pure[Unit, R](()))(x => settle(laws.meaning(x.law, x.asked, _ => None), sure = true, words))

  /** ALL THAT CAN BE COMPUTED, chosen by hand: the page with no model, and where a question of no law here leads */
  private def listed[R[_]](notes: Vector[Part], words: String = "")(using In[Ui, R], In[QuestionReader, R],
      In[Examples, R]): Unit ! R =
    def id(x: Find) = Formulas.id(x.law, x.asked)
    // those of a book that the question is about come first
    val near = shelf.fold(Vector.empty)(_.near(words, 5)).map(_.name)
    val finds = this.finds.sortBy(x => near.indexOf(x.law.name) match { case -1 => near.size; case i => i })
    // each row's name is its button: one press, as a list on a phone is used
    val list = Table(finds.toList)(Column.slot(w.find)(id), Column.text(w.from)(_.from)).keyedBy(id)
    show(Screen[Option[Find]](w.all)((notes :+ list)*)((finds.map(x => Button(x.label)(Option(x)).at(id(x))) :+
      Button(w.again)(None))*)).flatMap {
      case None => pure(())
      case Some(x) => settle(laws.meaning(x.law, x.asked, _ => None), sure = true, words) }

  /** what a person said, as the page writes it: m³ for m^3 */
  private def typed(said: String): String = w.units(App.pretty(said))
  /** a value, its units in the page's letters */
  private def shown(v: Named, q: Quantity): String = w.units(App.shown(v, q))

  private def bar(l: Loading): Part =
    import Part.Shape
    val (width, height) = (720.0, 28.0)
    Part.picture(width.toInt, height.toInt, f"${l.fraction * 100}%.0f%%")(Shape.Box(0, 4, width, 20, "axis", ""),
      Shape.Box(0, 4, math.max(2.0, width * l.fraction), 20, "plan", ""))

  private[page] def asked[R[_]](q: String, tried: Boolean)(
      using In[Ui, R], In[QuestionReader, R], In[Examples, R]): Unit ! R =
    def loading: Unit ! R = QuestionReader.progress[R].flatMap {
      case None => pure(())
      case Some(l) =>
        val step = if l.file == Loading.prepare then w.placing
          else w.megabytes((l.done / 1048576).toLong, (l.total / 1048576).toLong)
        working[R](w.title)(Part.text(w.loading), bar(l), Part.text(step)).flatMap(_ => loading) }
    loading.flatMap(_ => working[R](w.title)(Part.text(w.reading)))
      .flatMap(_ => QuestionReader.read[R](q, shelf.map(_ => laws))).flatMap {
      case Left(why) => listed(Vector(Part.warning(w.failed(why))), q)
      case Right(u) => settle(u.meaning, u.sure, q, Option.when(tried)(q)) }

  /** computed, or what is missing asked for first */
  private def settle[R[_]](meaning: Meaning, sure: Boolean, words: String, tried: Option[String] = None)(
      using In[Ui, R], In[QuestionReader, R], In[Examples, R]): Unit ! R =
    laws.answer(meaning) match
      case Formulas.Result.NoLaw => listed(Vector(Part.warning(w.none)), words)
      case Formulas.Result.Cannot(law, why) => listed(Vector(Part.problem(w.cannot(s"${law.name}: $why"))), words)
      case Formulas.Result.Missing(law, asked, vars) => missing(Find(law, asked), meaning, vars, sure, words, tried)
      case Formulas.Result.Found(law, asked, value, steps, taken) =>
        val x = Find(law, asked)
        val notes = Option.when(!sure)(Part.warning(w.doubt)).toVector ++
          taken.map(v => Part.info(w.taken(Formulas.label(law, v, w.lang), shown(v, Formulas.usual(v).get))))
        // the law in the page's words; solved for what is asked; with the values said
        def label(name: String) = law.vars.find(_.name == name).fold(name)(Formulas.label(law, _, w.lang))
        val said = meaning.toMap
        def given_(name: String) = law.vars.find(_.name == name).flatMap(v =>
          said.get(laws.key(law, v)).filter(_ != DomainSpec.notSaid).map(typed)
            .orElse(Option.when(taken.contains(v))(shown(v, Formulas.usual(v).get)))).getOrElse(label(name))
        val solved = Option.when(asked.name != law.vars.head.name)(Expr.parse(law.right).toOption).flatten
          .map(e => s"${label(law.vars.head.name)} = ${Written.expr(e, label)}").toVector
        val computed = steps.flatMap(s => Vector(s"${label(s.found)} = ${Written.expr(s.by, label)}",
          s"= ${Written.expr(s.by, given_)}")) :+ s"= ${shown(asked, value)}"
        // each page's line over its link; the pages with none to show come last
        val (clear, bare) = law.from.map(_.url).distinct
          .map(u => (Written.clearest(law.from.filter(_.url == u)), App.place(u)))
          .partition(_._1.nonEmpty)
        val read = (clear ++ bare).flatMap((line, link) => line.map(Part.text).toVector :+ link)
        // an example's own words over its answer: it was pressed, not typed
        val question = tried.map(q => Part.text(s"«$q»")).toVector
        show(Screen[Boolean](s"${x.label}: ${shown(asked, value)}")(
          (question ++ notes ++ Vector(understood(x, meaning),
          Part.section(w.how)((solved ++ computed).map(Part.text)*)) ++
          Option.when(read.nonEmpty)(Part.section(w.readAt)(read*)))*)(
          (tried.map(_ => Button(w.moreExamples)(true)).toList ++
            List(Button(w.again)(false), Button(w.wrong)(false)))*))
          .flatMap(more => if more then examples else pure(()))

  private def understood(x: Find, meaning: Meaning): Part =
    val said = meaning.toMap
    Part.section(w.understood)(Part.details(((w.find -> x.label) +: x.given_.flatMap(v =>
      said.get(laws.key(x.law, v)).filter(_ != DomainSpec.notSaid)
        .map(t => Formulas.label(x.law, v, w.lang) -> typed(t))))*))

  private def missing[R[_]](x: Find, meaning: Meaning, vars: Vector[Named], sure: Boolean, words: String,
      tried: Option[String])(
      using In[Ui, R], In[QuestionReader, R], In[Examples, R]): Unit ! R =
    // what the book itself says a value is, for the person to take or not
    val says = shelf.toVector.flatMap(s => vars.flatMap(v => s.told(v, words, 3).map(t =>
      Part.text(s"${Formulas.label(x.law, v, w.lang)}: ${typed(t.amount.words)} — «${t.sentence}»"))))
    val told = Option.when(says.nonEmpty)(Part.section(w.bookSays)(says*))
    // each field checked alone: what was written well stays when another is refused
    // an amount of the question stands in its place already, where there is one place for it
    val amounts = if shelf.isEmpty then Vector.empty else Said.in(words)
    def dim(v: Named) = Units.parse(v.unit).map(_.dim)
    def said(v: Named) = amounts.filter(a => dim(v).contains(a.quantity.dim)) match
      case Vector(one) if one.quantity.dim != Dim.none && vars.count(dim(_) == dim(v)) == 1 => one.words
      case _ => ""
    val f = Form.list(vars.toList.map(v =>
      Field.text(s"${Formulas.label(x.law, v, w.lang)}, ${w.units(App.pretty(v.unit))}").initially(said(v))
      .check(w.badValue)(App.value(v, _).nonEmpty)))
    show(Screen[Option[List[String]]](w.needed)((Option.when(!sure)(Part.warning(w.doubt)).toVector ++
      Vector(understood(x, meaning), Part.text(w.neededLead), f) ++ told)*)(
      Button.submit(w.compute, f)(Some(_)), Button(w.again)(None))).flatMap {
      case None => pure(())
      case Some(ts) =>
        val now = vars.zip(ts).flatMap((v, t) => App.value(v, t).map(laws.key(x.law, v) -> _)).toMap
        settle(meaning.map((k, v) => k -> now.getOrElse(k, v)), sure = true, words, tried) }

object App:
  /** where a law was read: a link where it is one, else what the text is called */
  def place(url: String): Part =
    if url.matches("https?://.*") then Part.link(Written.source(url), url) else Part.text(url)
  /** the key of the field of a question: there Enter asks, elsewhere it is a new line */
  val question = "question"
  /** a question typed on several lines, as the one line the model was taught on */
  def line(typed: String): String = typed.trim.replaceAll("\\s+", " ")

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
