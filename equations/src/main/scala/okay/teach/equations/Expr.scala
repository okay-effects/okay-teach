package okay.teach.equations

/** AN EXPRESSION OF A LAW (specs/equations.md §2): variables, exact constants, + − × ÷, integer powers, sqrt */
enum Expr:
  case Var(name: String)
  case Num(value: Rational)
  case Add(a: Expr, b: Expr)
  case Sub(a: Expr, b: Expr)
  case Mul(a: Expr, b: Expr)
  case Div(a: Expr, b: Expr)
  case Pow(a: Expr, k: Int)
  case Sqrt(a: Expr)
  /** a number with its unit, `100[km/h]`: the value is in coherent SI units */
  case Lit(q: Quantity)
  /** a function of its arguments: `sin`, `cos`, `ln`, `exp`, `abs`, `min`, `max`, `pi`, ... */
  case Call(name: String, args: Vector[Expr])
  /** a power with any exponent: exact when it is an integer */
  case PowE(a: Expr, b: Expr)

  def vars: Vector[String] = this match
    case Var(n) => Vector(n)
    case Num(_) => Vector.empty
    case Add(a, b) => a.vars ++ b.vars
    case Sub(a, b) => a.vars ++ b.vars
    case Mul(a, b) => a.vars ++ b.vars
    case Div(a, b) => a.vars ++ b.vars
    case Pow(a, _) => a.vars
    case Sqrt(a) => a.vars
    case Lit(_) => Vector.empty
    case Call(_, as) => as.flatMap(_.vars)
    case PowE(a, b) => a.vars ++ b.vars

  override def toString: String = this match
    case Var(n) => n
    case Num(v) => v.show()
    case Add(a, b) => s"($a + $b)"
    case Sub(a, b) => s"($a - $b)"
    case Mul(a, b) => s"$a * $b"
    case Div(a, b) => s"$a / $b"
    case Pow(a, k) => s"$a^$k"
    case Sqrt(a) => s"sqrt($a)"
    case Lit(q) => s"${q.value.show()}[${q.dim}]"
    case Call(n, as) => s"$n(${as.mkString(", ")})"
    case PowE(a, b) => s"$a^($b)"

object Expr:
  private val token =
    """\d+(?:\.\d+)?(?:[eE][-+]?\d+)?|\d+,\d+|\$?[A-Za-z_][A-Za-z0-9_]*|\[[^\]]*\]|[-+*/^(),°=]""".r

  /** an expression as written: `s / t`, `v0 + a * t`, `0.5 * a * t^2`, `sqrt(2 * g * h)`, `sin(30°)`, `5[V] / 100[ohm]`,
   * `min($a, $b)`, `x^0.5`; `$id` is a variable like any other; a `,` between digits is a decimal comma outside calls */
  def parse(text: String): Either[String, Expr] =
    val tokens = token.findAllIn(text).toVector
    var i = 0
    def peek = tokens.lift(i)
    def take() = { val t = tokens.lift(i).getOrElse(sys.error("the expression ends too early")); i += 1; t }
    def expect(t: String) = { val g = take(); if g != t then sys.error(s"`$t` expected, found `$g`") }
    def sum(): Expr =
      var e = product()
      while peek.exists(t => t == "+" || t == "-") do
        val op = take(); val b = product(); e = if op == "+" then Add(e, b) else Sub(e, b)
      e
    def product(): Expr =
      var e = unary()
      while peek.exists(t => t == "*" || t == "/") do
        val op = take(); val b = unary(); e = if op == "*" then Mul(e, b) else Div(e, b)
      e
    def unary(): Expr =
      if peek.contains("-") then { take(); Sub(Num(Rational.zero), unary()) }
      else if peek.contains("+") then { take(); unary() }
      else power()
    def power(): Expr =
      val b = atom()
      if peek.contains("^") then
        take()
        val k = unary()
        k match
          case Num(r) if r.d == 1 && r.n.isValidInt => Pow(b, r.n.toInt)
          case Sub(Num(z), Num(r)) if z.isZero && r.d == 1 && r.n.isValidInt => Pow(b, -r.n.toInt)
          case _ => PowE(b, k)
      else b
    def number(t: String): Expr =
      val r = Rational.parse(t).getOrElse(sys.error(s"`$t` is not a number"))
      peek match
        case Some(u) if u.startsWith("[") =>
          take()
          val unit = u.drop(1).dropRight(1)
          val q = Quantity.parse(s"$t $unit")
            .getOrElse(sys.error(s"unknown unit `$unit`"))
          Lit(q)
        case Some("°") => take(); Call("radians", Vector(Num(r)))
        case _ => Num(r)
    def atom(): Expr = take() match
      case "(" => val e = sum(); expect(")"); e
      case t if t.head.isDigit => number(t.replace(',', '.'))
      case t if t.head.isLetter || t.head == '_' || t.head == '$' =>
        val name = t.stripPrefix("$")
        if t.head != '$' && peek.contains("(") then
          take()
          val args = Vector.newBuilder[Expr]
          if !peek.contains(")") then
            args += sum()
            while peek.contains(",") do { take(); args += sum() }
          expect(")")
          val as = args.result()
          if name == "sqrt" && as.size == 1 then Sqrt(as.head) else Call(name, as)
        else if t.head != '$' && Expr.constants.contains(name) then Call(name, Vector.empty)
        else Var(name)
      case t => sys.error(s"unexpected `$t`")
    scala.util.Try { val e = sum(); if i != tokens.size then sys.error(s"left over: ${tokens.drop(i).mkString}"); e }
      .toEither.left.map(_.getMessage)

  /** the named constants, which are inexact numbers */
  val constants: Set[String] = Set("pi", "e")

  /** the value, and whether a step was inexact (a square root of a non-square) */
  def eval(e: Expr, values: Map[String, Rational]): Either[String, (Rational, Boolean)] = e match
    case Var(n) => values.get(n).map((_, false)).toRight(s"$n is not known")
    case Num(v) => Right((v, false))
    case Add(a, b) => two(a, b, values)(_ + _)
    case Sub(a, b) => two(a, b, values)(_ - _)
    case Mul(a, b) => two(a, b, values)(_ * _)
    case Div(a, b) =>
      for xi <- eval(a, values); yj <- eval(b, values)
        r <- if yj._1.isZero then Left(s"a division by zero in $e") else Right(xi._1 / yj._1)
      yield (r, xi._2 || yj._2)
    case Pow(a, k) =>
      eval(a, values).flatMap((x, i) => if x.isZero && k < 0 then Left(s"zero to a negative power in $e")
        else Right((x.pow(k), i)))
    case Sqrt(a) => eval(a, values).flatMap((x, i) => sqrt(x).map((r, exact) => (r, i || !exact)))
    case Lit(q) => Right((q.value, false))
    case PowE(a, b) => for xi <- eval(a, values); yj <- eval(b, values); r <- power(xi._1, yj._1)
      yield (r._1, xi._2 || yj._2 || r._2)
    case Call(n, as) => as.foldLeft[Either[String, (Vector[Rational], Boolean)]](Right((Vector.empty, false))) { (acc, a) =>
      for r <- acc; v <- eval(a, values) yield (r._1 :+ v._1, r._2 || v._2) }.flatMap((xs, i) => call(n, xs, e).map((r, ex) => (r, i || !ex)))

  private def two(a: Expr, b: Expr, values: Map[String, Rational])(f: (Rational, Rational) => Rational) =
    for xi <- eval(a, values); yj <- eval(b, values) yield (f(xi._1, yj._1), xi._2 || yj._2)

  /** the integer square root (Newton's method on BigInt: the same on the JVM and in Scala.js) */
  def isqrt(n: BigInt): BigInt =
    if n < 2 then n
    else
      var x = BigInt(1) << ((n.bitLength + 1) / 2)
      var y = (x + n / x) / 2
      while y < x do { x = y; y = (x + n / x) / 2 }
      x

  /** the square root: exact when numerator and denominator are squares, else to 1e-30 */
  def sqrt(x: Rational): Either[String, (Rational, Boolean)] =
    if x.signum < 0 then Left(s"the square root of a negative number ($x)")
    else
      val (a, b) = (isqrt(x.n), isqrt(x.d))
      if a * a == x.n && b * b == x.d then Right((Rational(a, b), true))
      else
        val scale = BigInt(10).pow(30)
        Right((Rational(isqrt(x.n * x.d * scale * scale), x.d * scale), false))


  /** a number from a double: the decimal it prints, exactly (inexact, the caller says so) */
  private def fromDouble(x: Double): Either[String, Rational] =
    if x.isNaN || x.isInfinite then Left(s"not a number ($x)") else Right(Rational.of(BigDecimal(x, java.math.MathContext(15))))

  /** a power with a non-integer exponent: a root when it is a fraction of an exact root, else by doubles */
  private def power(a: Rational, b: Rational): Either[String, (Rational, Boolean)] =
    if b.d == 1 && b.n.isValidInt then
      if a.isZero && b.signum < 0 then Left("zero to a negative power") else Right((a.pow(b.n.toInt), false))
    else if a.signum < 0 then Left(s"a negative number ($a) to the power $b")
    else fromDouble(math.pow(a.toBigDecimal.toDouble, b.toBigDecimal.toDouble)).map((_, true))

  private val unary: Map[String, Double => Double] = Map("sin" -> math.sin, "cos" -> math.cos, "tan" -> math.tan,
    "asin" -> math.asin, "acos" -> math.acos, "atan" -> math.atan, "ln" -> math.log, "log10" -> math.log10,
    "exp" -> math.exp, "radians" -> math.toRadians, "degrees" -> math.toDegrees, "cbrt" -> math.cbrt)

  /** a function of exact arguments: abs, min, max, sign, floor, ceil, round, pi, e exactly; the rest by doubles */
  private def call(name: String, xs: Vector[Rational], e: Expr): Either[String, (Rational, Boolean)] =
    def d(r: Rational) = r.toBigDecimal.toDouble
    def exact(r: Rational) = Right((r, true))
    (name, xs) match
      case ("pi", Vector()) => fromDouble(math.Pi).map((_, false))
      case ("e", Vector()) => fromDouble(math.E).map((_, false))
      case ("abs", Vector(x)) => exact(if x.signum < 0 then -x else x)
      case ("min", Vector(x, y)) => exact(if (x - y).signum <= 0 then x else y)
      case ("max", Vector(x, y)) => exact(if (x - y).signum >= 0 then x else y)
      case ("floor", Vector(x)) => exact(Rational(x.toBigDecimal.setScale(0, BigDecimal.RoundingMode.FLOOR).toBigInt))
      case ("ceil", Vector(x)) => exact(Rational(x.toBigDecimal.setScale(0, BigDecimal.RoundingMode.CEILING).toBigInt))
      case ("round", Vector(x)) => exact(Rational(x.toBigDecimal.setScale(0, BigDecimal.RoundingMode.HALF_UP).toBigInt))
      case (f, Vector(x)) if unary.contains(f) =>
        if f == "ln" && x.signum <= 0 then Left(s"the logarithm of $x in $e")
        else fromDouble(unary(f)(d(x))).map((_, false))
      case ("fact", Vector(x)) => integer(x, e).flatMap(n => if n < 0 || n > 2000 then Left(s"fact of $n in $e") else exact(Rational((1 to n).foldLeft(BigInt(1))(_ * _))))
      case ("comb", Vector(x, y)) => for n <- integer(x, e); k <- integer(y, e) yield (Rational(comb(n, k)), true)
      case ("perm", Vector(x, y)) => for n <- integer(x, e); k <- integer(y, e) yield (Rational((0 until k).foldLeft(BigInt(1))((a, i) => a * (n - i))), true)

      case ("gcd", Vector(x, y)) => for a <- bigint(x, e); b <- bigint(y, e) yield (Rational(a.gcd(b)), true)
      case ("lcm", Vector(x, y)) => for a <- bigint(x, e); b <- bigint(y, e) yield (Rational(if a == 0 || b == 0 then BigInt(0) else (a * b).abs / a.gcd(b)), true)
      case ("mod", Vector(x, y)) => if y.isZero then Left(s"mod by zero in $e") else exact(x - y * Rational((x / y).toBigDecimal.setScale(0, BigDecimal.RoundingMode.FLOOR).toBigInt))
      // finance, exact for whole periods: rate per period, n periods
      case ("pv", Vector(r, n, pmt)) => annuity(r, n, e).map((f, ex) => (pmt * f, ex))
      case ("fv", Vector(r, n, pmt)) => integer(n, e).flatMap(k => if r.isZero then exact(pmt * Rational(k)) else exact(pmt * ((Rational.one + r).pow(k) - Rational.one) / r))
      case ("pmt", Vector(r, n, pv)) => annuity(r, n, e).flatMap((f, ex) => if f.isZero then Left(s"pmt of nothing in $e") else Right((pv / f, ex)))
      case ("npv", r +: flows) if flows.nonEmpty =>
        val one = Rational.one + r
        if one.isZero then Left(s"npv at rate -1 in $e")
        else exact(flows.zipWithIndex.foldLeft(Rational.zero)((a, fi) => a + fi._1 / one.pow(fi._2)))
      case ("irr", flows) if flows.size >= 2 => irr(flows.map(_.toBigDecimal.toDouble)).flatMap(fromDouble).map((_, false))
      case (f, args) => Left(s"unknown function $f with ${args.size} arguments in $e")

  private def integer(x: Rational, e: Expr): Either[String, Int] =
    if x.d == 1 && x.n.isValidInt then Right(x.n.toInt) else Left(s"a whole number was expected, found $x in $e")
  private def bigint(x: Rational, e: Expr): Either[String, BigInt] =
    if x.d == 1 then Right(x.n) else Left(s"a whole number was expected, found $x in $e")
  private def comb(n: Int, k: Int): BigInt =
    if k < 0 || k > n then BigInt(0) else (0 until math.min(k, n - k)).foldLeft(BigInt(1))((a, i) => a * (n - i) / (i + 1))
  /** the present value of 1 a period for n periods at rate r: (1 - (1 + r)^-n) / r */
  private def annuity(r: Rational, n: Rational, e: Expr): Either[String, (Rational, Boolean)] =
    integer(n, e).flatMap { k =>
      if r.isZero then Right((Rational(k), true))
      else if (Rational.one + r).isZero then Left(s"rate -1 in $e")
      else Right(((Rational.one - (Rational.one + r).pow(-k)) / r, true)) }
  /** the internal rate of return of cash flows at periods 0, 1, ...: a root of the net present value, by bisection */
  private def irr(cf: Vector[Double]): Either[String, Double] =
    def npv(r: Double) = cf.zipWithIndex.map((c, i) => c / math.pow(1 + r, i)).sum
    var (lo, hi) = (-0.99, 10.0)
    if npv(lo) * npv(hi) > 0 then Left("the cash flows have no rate of return (no sign change)")
    else
      for _ <- 0 until 200 do
        val mid = (lo + hi) / 2
        if npv(lo) * npv(mid) <= 0 then hi = mid else lo = mid
      Right((lo + hi) / 2)

  private def callDim(name: String, ds: Vector[Dim], e: Expr): Either[String, Dim] = (name, ds) match
    case (("abs" | "floor" | "ceil" | "round"), Vector(x)) => Right(x)
    case (("min" | "max"), Vector(x, y)) => if x == y then Right(x) else Left(s"$e compares $x with $y")
    case (f, Vector(x)) if unary.contains(f) =>
      if x.isNone then Right(x) else Left(s"$f of a dimensioned value ($x) in $e")
    case (("fact" | "comb" | "perm" | "gcd" | "lcm" | "mod" | "pv" | "fv" | "pmt" | "npv" | "irr"), xs) =>
      if xs.forall(_.isNone) then Right(Dim.none) else Left(s"$name of dimensioned values in $e")
    case (_, Vector()) => Right(Dim.none)
    case _ => Left(s"unknown function $name in $e")

  /** the dimension of an expression, given the variables'; a sum of different dimensions is refused */
  def dim(e: Expr, dims: Map[String, Dim]): Either[String, Dim] = e match
    case Var(n) => dims.get(n).toRight(s"$n has no dimension declared")
    case Num(_) => Right(Dim.none)
    case Add(a, b) => same(a, b, dims, "+")
    case Sub(a, b) => same(a, b, dims, "-")
    case Mul(a, b) => for x <- dim(a, dims); y <- dim(b, dims) yield x * y
    case Div(a, b) => for x <- dim(a, dims); y <- dim(b, dims) yield x / y
    case Pow(a, k) => dim(a, dims).map(_.pow(k))
    case Sqrt(a) => dim(a, dims).flatMap(x => x.sqrt.toRight(s"the square root of $x in $e"))
    case Lit(q) => Right(q.dim)
    case PowE(a, b) => dim(a, dims).flatMap(x => if x.isNone then Right(x) else Left(s"a power of a dimensioned value with a non-integer exponent in $e"))
    case Call(n, as) => as.foldLeft[Either[String, Vector[Dim]]](Right(Vector.empty))((acc, a) => for r <- acc; x <- dim(a, dims) yield r :+ x).flatMap(ds => callDim(n, ds, e))

  private def same(a: Expr, b: Expr, dims: Map[String, Dim], op: String) =
    for x <- dim(a, dims); y <- dim(b, dims)
      r <- if x == y then Right(x) else Left(s"$a $op $b adds $x to $y")
    yield r

  /**
   * THE EQUATION `side = other` SOLVED FOR `x`, occurring once in `side` (specs/equations.md §2): inverted along the
   * path to it — + ↔ −, × ↔ ÷, a square ↔ its (nonnegative) root, a reciprocal ↔ a reciprocal
   */
  def isolate(side: Expr, other: Expr, x: String): Either[String, Expr] =
    def has(e: Expr) = e.vars.contains(x)
    side match
      case Var(n) if n == x => Right(other)
      case Add(a, b) => if has(a) then isolate(a, Sub(other, b), x) else isolate(b, Sub(other, a), x)
      case Sub(a, b) => if has(a) then isolate(a, Add(other, b), x) else isolate(b, Sub(a, other), x)
      case Mul(a, b) => if has(a) then isolate(a, Div(other, b), x) else isolate(b, Div(other, a), x)
      case Div(a, b) => if has(a) then isolate(a, Mul(other, b), x) else isolate(b, Div(a, other), x)
      case Pow(a, 2) => isolate(a, Sqrt(other), x)
      case Pow(a, 1) => isolate(a, other, x)
      case Pow(a, -1) => isolate(a, Div(Num(Rational.one), other), x)
      case Sqrt(a) => isolate(a, Pow(other, 2), x)
      case _ => Left(s"$x cannot be isolated in $side")
