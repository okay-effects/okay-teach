package okay.teach

import okay.calc.{Dim, Expr, Quantity, Units}
import okay.scala3.*

/** what a call is given for a value: an expression, or a person's word */
enum Arg:
  case Of(expr: Expr, words: String)
  case Asked
  override def toString: String = this match
    case Of(_, w) => w
    case Asked => "ask"

/** a line of a program (specs/solvers.md §2) */
enum Line:
  case Perform(name: String, solver: String, args: Vector[(String, Arg)])
  case Let(name: String, expr: Expr, words: String)
  case Give(expr: Expr, words: String)
  /** the text of the book searched: no value, but what to go on with */
  case Find(text: String)
  override def toString: String = this match
    case Perform(n, s, as) => s"$n <- $s(${as.map((k, a) => s"$k = $a").mkString(", ")})"
    case Let(n, _, w) => s"$n = $w"
    case Give(_, w) => s"give $w"
    case Find(t) => s"find \"$t\""

/** A PROGRAM OVER SOLVERS: lines run in turn, each performing one or computing from what is known */
final case class Program(lines: Vector[Line]):
  import Line.*
  override def toString: String = lines.mkString("\n")
  /** the operations it performs: its effect */
  def performs: Vector[String] = lines.collect { case Perform(_, s, _) => s }.distinct

  /** every line sound, told before anything runs; the dimension it gives, if it gives */
  def check(book: Solvers, known: Map[String, Dim] = Map.empty): Either[String, Option[Dim]] =
    lines.foldLeft[Either[String, (Map[String, Dim], Option[Dim])]](Right((known, None))) { (acc, l) =>
      acc.flatMap { (ds, gives) =>
        def dim(l: Give | Let | Perform) = Program.dim(book, ds, l).left.map(w => s"`$l`: $w")
        if gives.nonEmpty then Left(s"`$l` stands after `give`, which ends a program")
        else l match
          case l: Give => dim(l).map(d => (ds, Some(d)))
          case l: Let => dim(l).map(d => (ds + (l.name -> d), None))
          case l: Perform => dim(l).map(d => (ds + (l.name -> d), None))
          case Find(_) => Right((ds, None)) } }.map(_._2)

  /** the value it gives, if it does, and each line with what it came to */
  def run[R[_]](known: Map[String, Quantity])(using In[Solve, R])
      : Either[String, (Option[Quantity], Vector[String])] ! R =
    type Now = Either[String, (Map[String, Quantity], Option[Quantity], Vector[String])]
    lines.foldLeft(pure[Now, R](Right((known, None, Vector.empty)))) { (acc, l) => acc.flatMap {
      case Left(why) => pure(Left(why))
      case Right((now, _, how)) => l match
        case Find(t) => Solve.find[R](t).map(fs => Right((now, None, (how :+ l.toString) ++ Program.found(fs))))
        case l: (Give | Let | Perform) => Program.step[R](now, l).map(_.left.map(w => s"`$l`: $w").map { (q, inside) =>
          val said = how ++ inside.map("  " + _) :+ s"$l   # ${Amount.show(q)}"
          l match
            case Give(_, _) => (now, Some(q), said)
            case Let(n, _, _) => (now + (n -> q), None, said)
            case Perform(n, _, _) => (now + (n -> q), None, said) })
    } }.map(_.map((_, gives, how) => (gives, how)))

object Program:
  import Line.*

  /** what was found, as remarks under its line */
  def found(fs: Vector[Found]): Vector[String] =
    if fs.isEmpty then Vector("# the text says nothing of it")
    else fs.flatMap(f => s"# ${if f.heading.isEmpty then "" else s"${f.heading}: "}${f.sentence}" +:
      f.solvers.map(s => s"#   ${s.signature}"))

  /** one line's value, and how it was reached inside */
  def step[R[_]](now: Map[String, Quantity], l: Give | Let | Perform)(using In[Solve, R])
      : Either[String, (Quantity, Vector[String])] ! R =
    def value(e: Expr): Either[String, Quantity] =
      for d <- Expr.dim(e, now.view.mapValues(_.dim).toMap); v <- Expr.eval(e, now.view.mapValues(_.value).toMap)
      yield Quantity(v._1, d)
    l match
      case Give(e, _) => pure(value(e).map((_, Vector.empty)))
      case Let(_, e, _) => pure(value(e).map((_, Vector.empty)))
      case Perform(_, solver, args) =>
        // what is asked of a person is asked first: the call has all its values then
        val got = args.foldLeft(pure[Either[String, Map[String, Quantity]], R](Right(Map.empty))) {
          case (acc, (n, a)) => acc.flatMap {
            case Left(why) => pure(Left(why))
            case Right(done) => a match
              case Arg.Of(e, _) => pure(value(e).map(q => done + (n -> q)))
              case Arg.Asked => Solve.ask[R](Named(n, solver, "")).map(_.toRight(s"nobody said $n")
                .map(q => done + (n -> q))) } }
        got.flatMap {
          case Left(why) => pure(Left(why))
          case Right(as) => Solve.call[R](solver, as).map(_.map(s => (s.value, s.how))) }

  private def dim(book: Solvers, known: Map[String, Dim], l: Give | Let | Perform)
      : Either[String, Dim] = l match
    case Give(e, _) => Expr.dim(e, known)
    case Let(_, e, _) => Expr.dim(e, known)
    case Perform(_, solver, args) =>
      for
        s <- book.find(solver)
        _ <- args.map(_._1).diff(args.map(_._1).distinct).headOption.map(n => s"$n is given twice").toLeft(())
        out <- s.way.finds(s, args.map(_._1).toSet)
        _ <- args.foldLeft[Either[String, Unit]](Right(())) { case (acc, (n, a)) => acc.flatMap(_ => a match
          case Arg.Asked => Right(())
          case Arg.Of(e, w) =>
            val unit = s.value(n).fold("1")(_.unit)
            Expr.dim(e, known).flatMap(d => Either.cond(Units.parse(unit).exists(_.dim == d), (),
              s"$n is in $unit, and $w is in ${Amount.unit(d)}"))) }
      yield Units.parse(out.unit).fold(Dim.none)(_.dim)

  /** `72 km/h` and `20%` inside an expression, as okay-calc writes them */
  private val amount = ("""(\d+(?:[.,]\d+)?(?:[eE][+-]?\d+)?)\s*([A-Za-zµΩ][A-Za-zµΩ²³]*(?:\^-?\d+)?""" +
    """(?:[*/·][A-Za-zµΩ][A-Za-zµΩ²³]*(?:\^-?\d+)?)*)""").r
  def expr(text: String): Either[String, Expr] =
    // `e` is a name here, as any other (a model calls an energy so), and never Euler's number
    val percent = """\be\b""".r.replaceAllIn("""(\d+(?:[.,]\d+)?)\s*%""".r.replaceAllIn(text, "($1 / 100)"), "\\$e")
    // digits at the end of a name are no number: v2
    val out = StringBuilder()
    var at = 0
    for m <- amount.findAllMatchIn(percent) do
      val inName = m.start > 0 && { val c = percent(m.start - 1); c.isLetterOrDigit || "_.^".contains(c) }
      out ++= percent.substring(at, m.start)
      out ++= (if inName || Units.parse(m.group(2)).isEmpty then m.matched
        else s"${m.group(1).replace(',', '.')}[${m.group(2).replace("²", "^2").replace("³", "^3")}]")
      at = m.end
    Expr.parse(out.toString + percent.substring(at))

  private val name = "[A-Za-z_][A-Za-z0-9_]*"
  private val performs = s"""($name)\\s*(?:<-|←)\\s*($name)\\s*\\((.*)\\)""".r
  private val find = "find\\s+[\"“«](.+)[\"”»]".r
  private val let = s"""($name)\\s*=\\s*(.+)""".r

  private def args(text: String): Either[String, Vector[(String, Arg)]] =
    // a comma inside brackets parts nothing
    var deep = 0
    val parts = text.foldLeft(Vector(""))((ps, c) =>
      if c == '(' then deep += 1 else if c == ')' then deep -= 1
      if c == ',' && deep == 0 then ps :+ "" else ps.init :+ (ps.last + c)).map(_.trim).filter(_.nonEmpty)
    parts.foldLeft[Either[String, Vector[(String, Arg)]]](Right(Vector.empty))((acc, p) => acc.flatMap(done => p match
      case let(n, "ask") => Right(done :+ (n -> Arg.Asked))
      case let(n, e) => expr(e).map(x => done :+ (n -> Arg.Of(x, e.trim)))
      case other => Left(s"`value = ...` was expected, found `$other`")))

  def line(text: String): Either[String, Line] = (text.trim match
    case performs(n, s, as) => args(as).map(Perform(n, s, _))
    case t if t.startsWith("give ") => expr(t.drop(5)).map(Give(_, t.drop(5).trim))
    case find(t) => Right(Find(t.filter(_ != '"').trim))
    case let(n, e) => expr(e).map(Let(n, _, e.trim))
    case _ => Left("one of `name <- solver(value = ...)`, `name = expression`, `give expression`, " +
      "`find \"words\"` was expected"))
    .left.map(w => s"`${text.trim}`: $w")

  /** what stands after `#` is a remark; empty lines and a fence of ``` say nothing */
  def bare(text: String): Vector[String] = text.linesIterator.map(l => l.takeWhile(_ != '#').trim)
    .filter(l => l.nonEmpty && !l.startsWith("```")).toVector
  def parse(text: String): Either[String, Program] =
    bare(text).foldLeft[Either[String, Vector[Line]]](Right(Vector.empty))((acc, l) =>
      acc.flatMap(done => line(l).map(done :+ _))).map(Program(_))
