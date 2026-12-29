package okay.teach

import okay.calc.{Expr, Rational, Units}

/** a piece of a text: a word, a letter of a formula (its index with it), a number, or a sign */
enum Token:
  case Word(text: String)
  case Letter(text: String)
  case Number(text: String)
  case Sign(text: String)
  def text: String

/**
 * FORMULAS IN A TEXT, found and read by code (specs/solvers.md §3): `E_k = (1)/(2) m v^(2)`, `p = ρgh`,
 * "speed = distance / time". What a letter means is not asked here: a formula comes out over the text's own letters
 * and words.
 */
object FormulaText:
  import Token.*

  /** a letter of a mathematical alphabet (𝐅, 𝒗) as the plain one: Unicode has them in a row, A–Z and a–z of each */
  def plain(s: String): String =
    val out = StringBuilder()
    var i = 0
    while i < s.length do
      val c = s.codePointAt(i); val n = Character.charCount(c)
      val at = (c - 0x1d400) % 52
      out ++= (if c < 0x1d400 || c >= 0x1d6a4 then s.substring(i, i + n)
        else (if at < 26 then 'A' + at else 'a' + at - 26).toChar.toString)
      i += n
    out.toString

  private def greek(c: Char) = c >= 'α' && c <= 'ω' || c >= 'Α' && c <= 'Ω' || c == 'µ'
  private val raised = "⁰¹²³⁴⁵⁶⁷⁸⁹"
  private val lowered = "₀₁₂₃₄₅₆₇₈₉"

  /** a text into its pieces; a sign no rule knows is a piece too, and stops a formula there */
  def tokens(line: String): Vector[Token] =
    val s = plain(line).replace('−', '-').replace('–', '-').replace("½", "(1)/(2)").replace("¼", "(1)/(4)")
      .replace('⋅', '*').replace('·', '*').replace('×', '*').replace('÷', '/').replace("∆", "Δ")
    val out = Vector.newBuilder[Token]
    var i = 0
    def index(): String =
      // `v_0`, `E_kin`, `v₀`: the index is of the letter
      if i < s.length && lowered.contains(s(i)) then { i += 1; s"_${lowered.indexOf(s(i - 1))}" }
      else if i + 1 < s.length && s(i) == '_' && s(i + 1).isLetterOrDigit then
        val from = i; i += 1
        while i < s.length && s(i).isLetterOrDigit do i += 1
        s.substring(from, i)
      else ""
    while i < s.length do
      val c = s(i)
      if c.isWhitespace then i += 1
      else if c.isDigit then
        val from = i
        while i < s.length && (s(i).isDigit || (s(i) == '.' || s(i) == ',') && i + 1 < s.length && s(i + 1).isDigit) do
          i += 1
        out += Number(s.substring(from, i).replace(',', '.'))
      else if raised.contains(c) then { out += Sign("^"); out += Number(raised.indexOf(c).toString); i += 1 }
      else if c == 'Δ' then
        // a change of what follows: one letter with it
        i += 1
        while i < s.length && s(i) == ' ' do i += 1
        if i < s.length && s(i).isLetter then { val l = s(i); i += 1; out += Letter(s"Δ$l${index()}") }
        else out += Sign("Δ")
      else if greek(c) then { i += 1; out += Letter(s"$c${index()}") }
      else if c.isLetter then
        val from = i
        while i < s.length && (s(i).isLetter && !greek(s(i)) || s(i) == '\'' || s(i) == '’' || s(i) == '-' &&
          i > from + 1 && i + 1 < s.length && s(i + 1).isLetter) do i += 1
        val w = s.substring(from, i)
        if w.length == 1 then out += Letter(w + index())
        else if i < s.length && s(i) == '_' && w.length < 4 then out += Letter(w + index())
        else out += Word(w)
      else { out += Sign(c.toString); i += 1 }
    out.result()

  /** where a formula's sign of equality stands, and what it says: one name or letter by an expression over others */
  final case class Written(left: String, right: Expr, words: String)

  /** words that end a formula said in words */
  private val ends = Set("where", "and", "with", "if", "is", "are", "when", "for", "or", "which", "that", "then", "so",
    "gdzie", "i", "oraz", "где", "и", "де", "та", "або", "или", "lub", "because", "since", "but", "as", "in", "on",
    "at",
    "by", "we", "this", "it", "can")
  private val articles = Set("the", "a", "an", "its")
  private val roots = Set("sqrt", "√")
  /** words of two or three letters that are never letters side by side, but after a sign: `u t`, but "it" */
  private def side(w: String) = w.length <= 4 && !(w.length == 4 && w.forall(_.isLower) && w.forall(_ < 128)) &&
    !Set("sin", "cos", "tan", "log", "exp", "ln", "max", "min", "lim", "det", "per")(w.toLowerCase)

  /** a name in words as one key: "change in velocity" */
  private def phrase(ts: Vector[Token], from: Int): Option[(String, Int)] =
    var i = from
    while ts.lift(i).exists { case Word(w) => articles(w.toLowerCase); case Letter("a") => true; case _ => false } do
      i += 1
    val start = i
    def word(k: Int) = ts.lift(k).collect { case Word(w) => w }
    // a quantity that is known ends its name: "distance travelled by the car"
    val qualified = if word(i).exists(w => Learn.qualifier(w).nonEmpty) then 1 else 0
    Lexicon.at(k => word(i + qualified + k)) match
      case Some((_, n)) => Some((ts.slice(start, i + qualified + n).map(_.text).mkString(" "), i + qualified + n))
      case None =>
        while word(i).exists(w => i - start < 4 && (!ends(w.toLowerCase) || i > start && w.toLowerCase == "in")) do
          i += 1
        Option.when(i > start)((ts.slice(start, i).map(_.text).mkString(" "), i))

  /** the expression that begins at `from`, and where it ends; none where what stands there is no whole expression */
  private def expression(ts: Vector[Token], from: Int, inWords: Boolean): Option[(Expr, Int)] =
    import Expr.*
    var i = from
    var broken = false
    var lastJoined = false
    def sign(s: String) = ts.lift(i).contains(Sign(s))
    def fail(): Expr = { broken = true; Num(Rational.zero) }
    def sum(): Expr =
      var e = product()
      while !broken && (sign("+") || sign("-")) do
        val plus = sign("+"); i += 1
        val b = product(); e = if plus then Add(e, b) else Sub(e, b)
      e
    def begins: Boolean = ts.lift(i).exists {
      case Letter(_) | Number(_) => !inWords
      case Sign("(") | Sign("√") => !inWords
      case Word(w) => !inWords && (roots(w) || side(w) && w.length <= 3 && !ends(w) && Lexicon.at(k =>
        Option.when(k == 0)(w)).isEmpty)
      case _ => false }
    def product(): Expr =
      var e = power()
      var go = true
      while go && !broken do
        if sign("*") then { i += 1; e = Mul(e, power()) }
        else if sign("/") then { i += 1; e = Div(e, power()) }
        else if begins then e = Mul(e, power())
        else go = false
      e
    def power(): Expr =
      val b = atom()
      if !sign("^") then b
      else
        i += 1
        val open = sign("(")
        if open then i += 1
        val minus = sign("-")
        if minus then i += 1
        ts.lift(i) match
          case Some(Number(n)) if n.toIntOption.nonEmpty =>
            i += 1
            if open then { if sign(")") then i += 1 else fail() }
            // a power of a name of several letters is of its last: `mv²`
            val k = if minus then -n.toInt else n.toInt
            b match
              case Mul(a, last) if lastJoined => Mul(a, Pow(last, k))
              case _ => Pow(b, k)
          case _ => fail()
    def atom(): Expr =
      lastJoined = false
      ts.lift(i) match
        case Some(Number(n)) => i += 1; Rational.parse(n).fold(fail())(Num(_))
        case Some(Letter(l)) if !inWords => i += 1; Var(l)
        case Some(Sign("-")) if i == from => i += 1; Sub(Num(Rational.zero), power())
        case Some(Sign("(")) =>
          i += 1
          val e = sum()
          if sign(")") then { i += 1; e } else fail()
        case Some(Sign("√")) => i += 1; Sqrt(power())
        case Some(Word(w)) if roots(w) => i += 1; Sqrt(atom())
        // letters written together: `mgh`
        case Some(Word(w)) if !inWords && side(w) && Lexicon.at(k => Option.when(k == 0)(w)).isEmpty =>
          i += 1; lastJoined = w.length > 1
          w.map(c => Var(c.toString): Expr).reduce(Mul(_, _))
        case Some(Word(_)) => phrase(ts, i).fold(fail()) { (name, to) => i = to; Var(name) }
        case _ => fail()
    val e = sum()
    // `= 12.5 J`, `= 20 m/s`: a value with its unit, a step of a reckoning and no law
    val valued = (from until i).exists { k => (ts(k), ts.lift(k + 1)) match
      case (Number(n), Some(Letter(u))) => ts.lift(k - 1) != Some(Sign("^")) && Units.parse(u).nonEmpty &&
        (k + 2 >= i || n.length > 1)
      case (Number(n), _) => n.contains('.') && !n.startsWith("0.5") || n.length > 2
      case _ => false }
    // what follows must end it: a sign no rule knows (∂, ∑, an arrow) means that it was not read whole
    val whole = ts.lift(i).forall {
      case Sign(s) => ",.;:=)|?!…]\"".contains(s) || s == "≈"
      case Word(w) => !Set("sin", "cos", "tan", "log", "exp", "ln")(w)
      case Letter(_) | Number(_) => inWords }
    Option.when(!broken && whole && !valued)((e, i))

  /** the one name or letter that ends before `at`, with nothing of an expression before it */
  private def leftOf(ts: Vector[Token], at: Int): Option[String] =
    // `v ( t ) = ...`: a function of the time is the thing itself
    val end = if at >= 4 && ts(at - 1) == Sign(")") && ts(at - 3) == Sign("(") then at - 3 else at
    ts.lift(end - 1).flatMap {
      case Letter(l) => Option.when(ts.lift(end - 2).forall {
        case Letter(_) | Number(_) => false
        case Sign(s) => ".,;:|([\"".contains(s)
        case Word(w) => w.length > 2 || ends(w.toLowerCase) })(l)
      case Word(w) if w.length <= 3 && w.forall(_.isUpper) || w.length == 2 && w.head.isUpper => Some(w)
      case Word(_) =>
        // "force * distance travelled = ...": a part of a product is not what the formula is of
        def alone(from: Int) = ts.lift(from - 1).forall {
          case Sign(s) => ".,;:|([\"".contains(s)
          case Word(_) => true
          case _ => false }
        // the longest known name that ends here, else the words from the beginning of the line
        def word(k: Int) = ts.lift(k).collect { case Word(w) => w }
        (1 to 4).reverse.collectFirst(Function.unlift((n: Int) =>
          Lexicon.at(k => if k < n then word(end - n + k) else None).filter(_._2 == n).map { _ =>
            if word(end - n - 1).exists(w => Learn.qualifier(w).nonEmpty) then end - n - 1 else end - n
          })).filter(alone).map(from => ts.slice(from, end).map(_.text).mkString(" ")).orElse {
          val from = (0 until end).reverse.takeWhile(k => word(k).nonEmpty).lastOption.getOrElse(end)
          val ws = ts.slice(from, end).map(_.text)
          Option.when(ws.size <= 4 && alone(from) &&
            !ws.exists(w => ends(w.toLowerCase)))(ws.dropWhile(w => articles(w.toLowerCase)).mkString(" "))
            .filter(_.nonEmpty) }
      case _ => None }

  /** every formula of a line; and those that have an `=` and could not be read */
  def in(line: String): (Vector[Written], Vector[String]) =
    val ts = tokens(line)
    val found = ts.indices.filter(ts(_) == Sign("=")).toVector.map { at =>
      val inWords = ts.lift(at + 1).exists { case Word(w) => w.length > 3 || Lexicon.at(k =>
        Option.when(k == 0)(w)).nonEmpty; case _ => false } ||
        ts.lift(at + 1).contains(Sign("(")) && ts.lift(at + 2).exists { case Word(w) => w.length > 3; case _ => false }
      // in a chain `a = b = c` each is what the first is
      val head = (0 to at).reverse.find(k => ts(k) == Sign("=") && leftOf(ts, k).nonEmpty &&
        ts.slice(k + 1, at).forall(t => !t.isInstanceOf[Word] || t.text.length < 4))
      val words = ts.slice(math.max(0, at - 6), math.min(ts.size, at + 14)).map(_.text).mkString(" ").trim
      (for k <- head; l <- leftOf(ts, k); (e, _) <- expression(ts, at + 1, inWords)
        if e.vars.nonEmpty yield Written(l, e, excerpt(line, l))).toRight(words) }
    (found.collect { case Right(w) => w }, found.collect { case Left(w) => w })

  /** the line where the formula stands, cut to what a person reads at a glance */
  private def excerpt(line: String, left: String): String =
    if line.length <= 140 then line.trim
    else
      val eq = line.indexOf('=', math.max(0, line.indexOf(left)))
      val from = math.max(0, eq - 60)
      line.substring(from, math.min(line.length, from + 140)).trim
