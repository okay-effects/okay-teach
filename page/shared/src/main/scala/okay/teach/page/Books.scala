package okay.teach.page

import okay.business.model.{Button, Clipboard, Column, Field, Form, Part, Screen, Settings, Table, Ui}
import okay.business.scala3.*
import okay.effects.json.Json
import okay.teach.*
import okay.teach.equations.Said

/** a book read and kept on the device: its solvers in their language */
final case class Kept(title: String, place: String, text: String)

private enum Leaf:
  case Open(solver: Solver)
  case Ask(question: String)
  case Program, Model, Text, Remove, Back

/**
 * A BOOK OR AN ARTICLE READ INTO SOLVERS (specs/solvers.md §3), by code alone and on the device: a link, a pasted text
 * or a file; what it comes to is kept as text in the language of solvers. Its solvers are used by hand, by a question
 * in one's own words, and by a program, written here or by a language model that was given the book's card.
 */
final class Books(w: Words):
  private val name = "books"

  def kept[R[_]](using In[Settings, R]): Vector[Kept] ! R = setting[R](name).map(_.fold(Vector.empty)(t =>
    Json.fromText(t).list.toVector.map(j => Kept(j("title").string, j("place").string, j("text").string))))
  private def keepAll[R[_]](books: Vector[Kept])(using In[Settings, R]): Unit ! R =
    keep[R](name, Json.Arr(books.map(k => Json.obj("title" -> Json.Str(k.title), "place" -> Json.Str(k.place),
      "text" -> Json.Str(k.text)))).render)
  private def without[R[_]](k: Kept)(using In[Settings, R]): Vector[Kept] ! R =
    kept[R].map(_.filterNot(o => o.title == k.title && o.place == k.place))

  def id(k: Kept): String = s"book-${(k.title + k.place).hashCode.toHexString}"
  def list(books: Vector[Kept]): Part =
    Table(books.toList)(Column.slot("")(id), Column.text("")(k => w.solvers(solvers(k).all.size))).keyedBy(id)
  /** the book from both sides: its solvers, and its text as a matrix; one read before texts were kept has no text */
  private def shelf[R[_]](k: Kept)(using In[Library, R]): Shelf ! R =
    Library.get[R](id(k)).map(t => Shelf(solvers(k), t.fold(Vector.empty)(Library.plain)))
  private def solvers(k: Kept): Solvers = SolverText.parse(k.text).getOrElse(Solvers(Vector.empty))

  /** a book, what of it became no solver, and its text */
  private type Read = (Kept, Vector[(String, String)], String)

  /** THE TEXT ASKED FOR, READ, AND ITS BOOK OPENED */
  def learn[R[_]](using In[Ui, R], In[QuestionReader, R], In[Examples, R], In[Library, R], In[Settings, R],
      In[Clipboard, R]): Unit ! R =
    def form(notes: Vector[Part]): Unit ! R =
      val f = Form((Field.text(w.link).keyed("link").optional, Field.file(w.text, ".txt,.md,.html,.htm").keyed("text")
        .optional))
      show(Screen[Option[(Option[String], Option[String])]](w.learn)(((Part.text(w.learnLead) +: notes) :+ f)*)(
        Button.submit(w.read, f)(Some(_)), Button(w.back)(None))).flatMap {
        case None => pure(())
        case Some((None, None)) => form(Vector(Part.warning(w.nothingGiven)))
        case Some((link, text)) => working[R](w.learn)(Part.text(w.learning)).flatMap(_ => got(link, text)).flatMap {
          case Left(why) => form(Vector(Part.problem(why)))
          case Right((k, refused, text)) if solvers(k).all.isEmpty && Index.words(text).isEmpty =>
            form(Vector(Part.warning(w.noLaws(k.title))) ++ notTaken(refused))
          case Right((k, refused, text)) =>
            for
              others <- without[R](k)
              _ <- keepAll[R](k +: others)
              put <- Library.put[R](id(k), text)
              _ <- open[R](k, notTaken(refused) ++ Option.when(!put)(Part.warning(w.notKept)))
            yield () } }
    def got(link: Option[String], text: Option[String]): Either[String, Read] ! R =
      link.filter(_ => text.isEmpty).fold(of(text.getOrElse(""), w.yourText))(l =>
        Library.fetch[R](l).flatMap(_.fold(why => pure(Left(w.notFetched(why))), of(_, l))))
    def of(text: String, place: String): Either[String, Read] ! R =
      def learnt(title: String, ps: Vector[(String, String)]) =
        val l = Learn.from(ps, place)
        Right((Kept(title, place, SolverText.write(l.book)), l.refused, Library.written(ps)))
      Library.kind(text) match
        case Library.Kind.Pdf => pure(Left(w.pdf))
        case Library.Kind.Book(Left(why)) => pure(Left(w.badBook(why)))
        case Library.Kind.Book(Right(b)) => pure(Right((Kept(b.all.head.name.replace('_', ' '), place,
          SolverText.write(b)), Vector.empty, "")))
        case Library.Kind.Page => Library.parse[R](text).map { h =>
          val (title, ps) = Html.passages(h)
          learnt(if title.isEmpty then place else title, ps) }
        case Library.Kind.Plain =>
          val ps = Library.plain(text)
          pure(learnt(ps.flatMap((h, t) => h +: t.linesIterator.toVector).map(_.trim).find(_.nonEmpty)
            .fold(place)(l => if l.length <= 60 then l else l.take(57) + "…"), ps))
    form(Vector.empty)

  private def notTaken(refused: Vector[(String, String)]): Vector[Part] = Option.when(refused.nonEmpty)(
    Part.help(w.refused(refused.size))(refused.take(200).map((words, why) => Part.text(s"$words — $why"))*)).toVector

  /** THE BOOK: its solvers by name, its text to search, and the ways to use them */
  def open[R[_]](k: Kept, notes: Vector[Part] = Vector.empty)(using In[Ui, R], In[QuestionReader, R],
      In[Examples, R], In[Library, R], In[Settings, R], In[Clipboard, R]): Unit ! R =
    shelf[R](k).flatMap(opened[R](k, _, notes))

  private def opened[R[_]](k: Kept, shelf: Shelf, notes: Vector[Part])(using In[Ui, R], In[QuestionReader, R],
      In[Examples, R], In[Library, R], In[Settings, R], In[Clipboard, R]): Unit ! R =
    val book = shelf.solvers
    val app = App(book.formulas, w, Some(shelf))
    val f = Form(Tuple1(Field.longText(w.question).keyed(App.question)))
    val some = book.all.nonEmpty
    val list = if some then Part.section(w.solvers(book.all.size))(table(book.all)) else Part.info(w.onlyText)
    val asks = List(Button.submit(w.ask, f)(q => Leaf.Ask(App.line(q._1))))
    val uses = if some then List(Button(w.program)(Leaf.Program), Button(w.forModel)(Leaf.Model),
      Button(w.asText)(Leaf.Text)) else Nil
    def again = opened[R](k, shelf, notes)
    show(Screen[Leaf](k.title)((Vector(App.place(k.place), f, list) ++ notes)*)(
      (asks ++ uses ++ List(Button(w.remove)(Leaf.Remove), Button(w.back)(Leaf.Back)) ++
        book.all.map(s => Button(label(s))(Leaf.Open(s)).at(row(s))))*)).flatMap {
      case Leaf.Back => pure(())
      case Leaf.Remove => without[R](k).flatMap(keepAll[R](_)).flatMap(_ => Library.put[R](id(k), "")).map(_ => ())
      case Leaf.Ask(q) => (if shelf.isEmpty then app.asked[R](q, tried = false) else found[R](shelf, app, q))
        .flatMap(_ => again)
      case Leaf.Program => program[R](shelf, ModelProgram.example(book).fold("")(_._2)).flatMap(_ => again)
      case Leaf.Model => text[R](w.forModel, w.forModelLead, ModelProgram.card(book)).flatMap(_ => again)
      case Leaf.Text => text[R](w.asText, w.asTextLead, k.text).flatMap(_ => again)
      case Leaf.Open(s) => one[R](shelf, app, s).flatMap(_ => again) }

  private def row(s: Solver) = s"solver-${s.name}"
  private def label(s: Solver) = called(s.values.head)
  private def table(solvers: Vector[Solver]) = Table(solvers.toList)(Column.slot(w.find)(row),
    Column.text(w.from)(s => s.values.tail.map(called(_)).mkString(", ")), Column.text(w.solver)(_.name),
    Column.text(w.checked)(s => if s.proved.nonEmpty then w.proved else w.fits)).keyedBy(row)

  private enum Next:
    case Use(solver: Solver)
    case Read, Model, Back

  /** WHAT THE BOOK HAS FOR A QUESTION, at once and with no model: the solvers it is about, and passages of the text.
   * From here a solver is used by hand, or the question is read by the page's model and computed */
  private def found[R[_]](shelf: Shelf, app: App, question: String)(using In[Ui, R], In[QuestionReader, R],
      In[Examples, R], In[Clipboard, R]): Unit ! R =
    val solvers = shelf.near(question, 3)
    val passages = shelf.find(question, 5)
    val related = shelf.around(question, 6)
    val parts = Option.when(solvers.nonEmpty)(Part.section(w.about)(table(solvers))).toVector ++
      passages.map(p => Part.section(if p.heading.isEmpty then w.passage else p.heading)((
        Vector(Part.text(s"«${p.sentence}»")) ++
        Option.when(p.solvers.nonEmpty)(Part.text(s"${w.solver}: ${p.solvers.map(_.name).mkString(", ")}")) ++
        Option.when(p.passage.trim != p.sentence)(Part.help(w.whole)(p.passage.linesIterator.map(Part.text).toVector*))
        )*)) ++
      Option.when(related.nonEmpty)(Part.text(w.related(related.mkString(", ")))) ++
      Option.when(passages.isEmpty)(Part.warning(w.notFound))
    val again = () => found[R](shelf, app, question)
    show(Screen[Next](question)(parts*)((solvers.map(s => Button(label(s))(Next.Use(s)).at(row(s))) ++
      Option.when(shelf.solvers.all.nonEmpty)(Button(w.readIt)(Next.Read)) ++
      Vector(Button(w.forModel)(Next.Model), Button(w.back)(Next.Back)))*)).flatMap {
      case Next.Back => pure(())
      case Next.Read => app.asked[R](question, tried = false).flatMap(_ => again())
      case Next.Model => text[R](w.forModel, w.forModelFound, ModelProgram.card(shelf, question, 8, 5))
        .flatMap(_ => again())
      case Next.Use(s) => one[R](shelf, app, s, question).flatMap(_ => again()) }

  /** what a value is called on the page */
  private def called(v: Named): String = v.in.getOrElse(w.lang,
    if v.means.nonEmpty then v.means else v.name.replace('_', ' '))

  /** ONE SOLVER: its values, how it answers, how it was checked, its place; a formula finds any of its values, a plan
   * is performed by a program */
  private def one[R[_]](shelf: Shelf, app: App, s: Solver, question: String = "")(using In[Ui, R],
      In[QuestionReader, R], In[Examples, R])
      : Unit ! R =
    val finds = shelf.solvers.formulas.finds.filter(_._1.name == s.name).map(_._2)
    val values = s.values.map(v => s"${v.name}, ${w.units(App.pretty(v.unit))}" ->
      (called(v) + v.usual.fold("")(u => s"; ${w.usually(w.units(App.pretty(u)))}")))
    val trust = s.proved match
      case Vector() => if s.way.kind == "formula" then Vector(Part.warning(w.fitsLead)) else Vector.empty
      case ps => ps.map(p => Part.info(w.provedBy(p)))
    val places = s.read.flatMap(p => Vector(Part.text(s"«${p.words}»"), App.place(p.url)))
    show(Screen[Option[Named]](s.name)((trust ++ Vector(Part.code(s.way.lines.mkString("\n")),
      Part.section(w.values)(Part.details(values*))) ++
      Option.when(places.nonEmpty)(Part.section(w.readAt)(places*)) :+ Part.text(w.findWhich))*)(
      ((if finds.isEmpty then Vector(s.values.head) else finds).map(v => Button(called(v))(Option(v))) :+
        Button(w.back)(None))*)).flatMap {
      case None => pure(())
      case Some(v) if finds.nonEmpty => app.compute[R](s.name, v.name, question)
      case Some(_) => program[R](shelf, s"x <- ${s.name}(${s.values.tail.filter(_.usual.isEmpty)
        .map(v => s"${v.name} = ask").mkString(", ")})\ngive x") }

  /** A PROGRAM OVER THE BOOK, written and run: each line with its value beside it */
  private def program[R[_]](shelf: Shelf, written: String, notes: Vector[Part] = Vector.empty)(using In[Ui, R])
      : Unit ! R =
    val book = shelf.solvers
    val f = Form.one(Field.longText(w.program).keyed("program").initially(written))
    val signatures = book.all.map(s => s"${s.name}(${s.values.map(v => s"${v.name}: ${v.unit}").mkString(", ")})")
    show(Screen[Option[String]](w.program)(((Part.text(w.programLead) +: notes) ++
      Vector(f, Part.help(w.solvers(book.all.size))(Part.code(signatures.mkString("\n")))))*)(
      Button.submit(w.run, f)(Some(_)), Button(w.back)(None))).flatMap {
      case None => pure(())
      case Some(t) => Program.parse(t).flatMap(p => p.check(book).map(_ => p)) match
        case Left(why) => program[R](shelf, t, Vector(Part.problem(why)))
        case Right(p) => Solve.by[R + Solve, R, Either[String, (Option[okay.calc.Quantity], Vector[String])]](book,
          said[R](book, _), shelf.find(_, 3))(p.run[R + Solve](Map.empty)).flatMap {
          case Left(why) => program[R](shelf, t, Vector(Part.problem(why)))
          case Right((q, how)) => program[R](shelf, t, q.map(v =>
            Part.info(s"${w.answer}: ${w.units(App.pretty(Amount.show(v)))}")).toVector :+
            Part.code(how.mkString("\n"))) } }

  /** a value a program leaves to the person; `what.means` is the solver that needs it */
  private def said[R[_]](book: Solvers, what: Named)(using In[Ui, R]): Option[okay.calc.Quantity] ! R =
    book.find(what.means).toOption.flatMap(_.value(what.name)).fold(
      pure[Option[okay.calc.Quantity], R](None)) { v =>
      val f = Form.one(Field.text(s"${called(v)}, ${w.units(App.pretty(v.unit))}").keyed("value")
        .check(w.badValue)(App.value(v, _).nonEmpty))
      show(Screen[Option[String]](w.needed)(Part.text(w.neededLead), f)(Button.submit(w.compute, f)(Some(_)),
        Button(w.back)(None))).map(_.flatMap(App.value(v, _)).flatMap(Said.in(_).headOption).map(_.quantity)) }

  /** a text to be taken elsewhere */
  private def text[R[_]](title: String, lead: String, body: String, notes: Vector[Part] = Vector.empty)(
      using In[Ui, R], In[Clipboard, R]): Unit ! R =
    show(Screen[Boolean](title)(((Part.text(lead) +: notes) :+ Part.code(body))*)(Button(w.copy)(true),
      Button(w.back)(false))).flatMap {
      case false => pure(())
      case true => copy[R](body).flatMap(ok =>
        text[R](title, lead, body, Vector(if ok then Part.info(w.copied) else Part.warning(w.notCopied)))) }
