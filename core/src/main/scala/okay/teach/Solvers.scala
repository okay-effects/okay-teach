package okay.teach

import okay.calc.{Dim, Expr, Quantity, Units}
import okay.scala3.*
import okay.teach.Place

/** what a solver gave: the value it was asked for, and how, a line a step */
final case class Solved(of: Named, value: Quantity, how: Vector[String])

/**
 * A SOLVER IS AN EFFECT OF WHOEVER WRITES A PROGRAM (specs/solvers.md §1), a language model or a person: it is
 * performed by its name with the values that are known, and the program goes on from the answer. `Ask` is the
 * operation of a value nobody has said: a person is asked for it.
 */
enum Solve[X]:
  case Call(solver: String, args: Map[String, Quantity]) extends Solve[Either[String, Solved]]
  case Ask(what: Named) extends Solve[Option[Quantity]]
  /** the text of the book searched: its passages, and the solvers read in them */
  case Find(words: String) extends Solve[Vector[Found]]

object Solve:
  type Answer = Either[String, Solved]
  def call[R[_]](solver: String, args: Map[String, Quantity])(using In[Solve, R]): Answer ! R =
    perform[Solve](Call(solver, args))
  def find[R[_]](words: String)(using In[Solve, R]): Vector[Found] ! R = perform[Solve](Find(words))
  def ask[R[_]](what: Named)(using In[Solve, R]): Option[Quantity] ! R = perform[Solve](Ask(what))

  /** THE BOOK AS THE HANDLER: a call is answered as its solver does, which may perform others of the book in its
   * turn; what is asked of a person goes to `person`, what is looked for in its text to `text` */
  def by[R[_], Rest[_], A](book: Solvers, person: Named => Option[Quantity] ! Rest,
      text: String => Vector[Found] = _ => Vector.empty)(p: A ! R)(
      using Split[Solve, R, Rest]): A ! Rest =
    handle(p, Handler.general[Solve, Rest, A, A](pure)([X] => (op: Solve[X], k: X => A ! Rest) => op match
      case Call(name, args) => book.find(name) match
        case Left(why) => k(Left(why))
        case Right(s) => by[Rest + Solve, Rest, Answer](book, person, text)(
          s.way.answer[Rest + Solve](s, args)).flatMap(k)
      case Ask(what) => person(what).flatMap(k)
      case Find(words) => k(text(words))))

  /** with nobody to ask */
  def alone[A](book: Solvers)(p: A ! Solve): A = run(by[Solve, Pure, A](book, _ => pure(None))(p))

/** HOW A SOLVER ANSWERS: the handler of its operation. `lines` is how it is written after `by <kind>` */
trait Way:
  def kind: String
  def lines: Vector[String]
  /** what is wrong with it, said before anything runs */
  def check(solver: Solver, book: Solvers): Either[String, Unit]
  /** the value these arguments leave to be found */
  def finds(solver: Solver, given_ : Set[String]): Either[String, Named]
  /** the answer: a program that may perform other solvers */
  def answer[R[_]](solver: Solver, args: Map[String, Quantity])(using In[Solve, R]): Solve.Answer ! R

/** WHERE THE LANGUAGE GROWS: a kind of handler is a word and a reader of the lines after it */
final case class Kind(word: String, read: (Vector[Named], Vector[String]) => Either[String, Way])

/** A SOLVER: its name, what it is for, the values it relates (the signature of the operation), how it answers;
 * where it was read, and the words of the book that came out by it */
final case class Solver(name: String, about: String, values: Vector[Named], way: Way,
    read: Vector[Place] = Vector.empty, proved: Vector[String] = Vector.empty):
  def value(n: String): Option[Named] = values.find(_.name == n)
  /** the operation as whoever writes a program is told it */
  def signature: String = s"$name(${values.map(v => s"${v.name}: ${v.unit}${v.usual.fold("")(u => s" = $u")}")
    .mkString(", ")})${if way.kind == "plan" then s" gives ${values.head.name}" else ""}" +
    (if about.isEmpty then "" else s"   # $about")
  /** the one value left out is found; those with a usual value may be left out besides */
  def leftOut(given_ : Set[String]): Either[String, Named] =
    val out = values.filterNot(v => given_(v.name))
    given_.find(value(_).isEmpty).map(g => s"$name has no value '$g': it has ${values.map(_.name).mkString(", ")}")
      .toLeft(()).flatMap(_ => (if out.size > 1 then out.filter(_.usual.isEmpty) else out) match
        case Vector(one) => Right(one)
        case Vector() if out.isEmpty => Left(s"$name was given every value: leave out the one to be found")
        case Vector() => Right(out.head)
        case more => Left(s"$name needs all its values but one: still without ${more.map(_.name).mkString(", ")}"))

/** a book's solvers, in their order */
final case class Solvers(all: Vector[Solver]):
  def find(name: String): Either[String, Solver] = all.find(_.name == name)
    .toRight(s"no solver '$name' here; there are: ${all.map(_.name).mkString(", ")}")
  /** every name once, every way sound */
  def check: Either[String, Unit] =
    val twice = all.map(_.name).diff(all.map(_.name).distinct).headOption.map(n => s"two solvers are called $n")
    val named = all.flatMap(s => s.values.map(_.name).diff(s.values.map(_.name).distinct).headOption
      .map(v => s"${s.name}: two values are called $v")).headOption
    val constant = all.flatMap(s => s.values.find(v => Expr.constants(v.name))
      .map(v => s"${s.name}: '${v.name}' is a number's own name, call the value otherwise")).headOption
    val units = all.flatMap(s => s.values.find(v => Units.parse(v.unit).isEmpty)
      .map(v => s"${s.name}: the unit '${v.unit}' of ${v.name} is not known")).headOption
    twice.orElse(named).orElse(constant).orElse(units).toLeft(()).flatMap(_ =>
      all.foldLeft[Either[String, Unit]](Right(()))((acc, s) =>
        acc.flatMap(_ => s.way.check(s, this).left.map(w => s"${s.name}: $w"))))
  /** those that are formulas, as the page's reader of questions takes them */
  def formulas: Formulas = Formulas(all.collect { case Solver(n, a, vs, ByFormula(left, right), read, _) =>
    Formula(n, a, vs.filter(_.name == left) ++ vs.filter(_.name != left), right.toString, read) })

/** `by formula v = distance / time`: solved for whichever value is left out */
final case class ByFormula(left: String, right: Expr) extends Way:
  def kind: String = "formula"
  def lines: Vector[String] = Vector(s"$left = $right")
  private def formula(s: Solver) = Formula(s.name, "", s.values.filter(_.name == left) ++
    s.values.filter(_.name != left), right.toString)
  def check(s: Solver, book: Solvers): Either[String, Unit] =
    val names = s.values.map(_.name).toSet
    val used: Set[String] = right.vars.toSet + left
    (used -- names).headOption.map(v => s"'$v' of the formula is not among its values")
      .orElse((names -- used).headOption.map(v => s"the value '$v' is not in the formula")).toLeft(())
      .flatMap(_ => Formulas.theory(formula(s)).map(_ => ()))
  def finds(s: Solver, given_ : Set[String]): Either[String, Named] = s.leftOut(given_).flatMap(v =>
    if (left +: right.vars).count(_ == v.name) == 1 then Right(v)
    else Left(s"${s.name} cannot be solved for ${v.name}"))
  def answer[R[_]](s: Solver, args: Map[String, Quantity])(using In[Solve, R]): Solve.Answer ! R = pure(
    for
      v <- finds(s, args.keySet)
      usual = s.values.filter(u => u.name != v.name && !args.contains(u.name))
        .flatMap(u => u.usual.flatMap(Quantity.parse).map(u.name -> _))
      theory <- Formulas.theory(formula(s))
      got <- theory.solve(args ++ usual, v.name)
    yield
      val by = got._2.lastOption.fold("")(x => s"${x.found} = ${x.by}")
      Solved(v, got._1, usual.map((n, q) => s"$n = ${Amount.show(q)}, as usual") :+ s"$by = ${Amount.show(got._1)}"))

object ByFormula:
  val kind: Kind = Kind("formula", (_, lines) => lines.map(_.trim).filter(_.nonEmpty) match
    case Vector(one) if one.contains('=') =>
      val (l, r) = one.splitAt(one.indexOf('='))
      Expr.parse(r.drop(1)).map(ByFormula(l.trim, _)).left.map(w => s"the formula does not parse: $w")
    case other => Left(s"one line `value = expression` was expected, found: ${other.mkString("; ")}"))

/** `by plan`: a program over the other solvers, its names the solver's values */
final case class ByPlan(program: Program) extends Way:
  def kind: String = "plan"
  def lines: Vector[String] = program.lines.map(_.toString)
  private def dims(s: Solver) = s.values.map(v => v.name -> Units.parse(v.unit).fold(Dim.none)(_.dim)).toMap
  /** a plan has one direction: its first value is what it gives */
  def finds(s: Solver, given_ : Set[String]): Either[String, Named] =
    val need = s.values.drop(1).filter(v => !given_(v.name) && v.usual.isEmpty)
    s.leftOut(given_ ++ s.values.drop(1).map(_.name)).flatMap(v => if need.isEmpty then Right(v)
      else Left(s"${s.name} still needs ${need.map(_.name).mkString(", ")}"))
  def check(s: Solver, book: Solvers): Either[String, Unit] =
    // a plan that comes back to itself would never end
    def reaches(from: Program, seen: Set[String]): Boolean = from.performs.exists(n => n == s.name ||
      !seen(n) && book.find(n).exists(_.way match { case ByPlan(p) => reaches(p, seen + n); case _ => false }))
    if reaches(program, Set.empty) then Left("the plan performs itself")
    else program.check(book, dims(s) - s.values.head.name).flatMap {
      case None => Left("the plan does not `give` anything")
      case Some(d) if d != dims(s)(s.values.head.name) =>
        Left(s"the plan gives ${Amount.unit(d)}, and ${s.values.head.name} is in ${s.values.head.unit}")
      case _ => Right(()) }
  def answer[R[_]](s: Solver, args: Map[String, Quantity])(using In[Solve, R]): Solve.Answer ! R =
    finds(s, args.keySet) match
      case Left(why) => pure(Left(why))
      case Right(v) =>
        val usual = s.values.flatMap(u => u.usual.flatMap(Quantity.parse).map(u.name -> _)).toMap
        program.run[R](usual ++ args).map(_.flatMap((q, how) =>
          q.map(Solved(v, _, how)).toRight(s"${s.name}: the plan does not `give` anything")))

object ByPlan:
  val kind: Kind = Kind("plan", (_, lines) => Program.parse(lines.mkString("\n")).map(ByPlan(_)))

/** quantities in the units people name them by */
object Amount:
  private val units = Vector("1", "m", "kg", "s", "m/s", "m/s^2", "N", "J", "W", "Pa", "m^2", "m^3", "kg/m^3", "m^3/s",
    "A", "V", "ohm", "C", "K", "mol", "Hz", "N/m", "kg*m/s", "J/kg", "J/K", "V/m", "kg/mol", "J/kg/K")
    .flatMap(u => Units.parse(u).map(_.dim -> u)).distinctBy(_._1).toMap
  def unit(d: Dim): String = units.getOrElse(d, d.toString.replace("·", "*"))
  def show(q: Quantity): String =
    val u = unit(q.dim)
    if u == "1" then q.value.show() else s"${q.value.show()} $u"
