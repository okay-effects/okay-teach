package okay.teach.page

import okay.calc.{Expr, Rational}
import okay.teach.Place

/** FORMULAS AS PEOPLE WRITE THEM: a law in the words of the page's language (½ · mass · velocity²), and a page's own
 * line in usual notation. The very words a law was judged by stay in `laws.json`; here is only how they are shown. */
object Written:
  private val half = Rational.parse("0.5")
  private val raised = "⁰¹²³⁴⁵⁶⁷⁸⁹"
  private def power(k: Int): String = (if k < 0 then "⁻" else "") + k.abs.toString.map(c => raised(c - '0'))

  /** an expression, each variable as `name` says it: its label, or the value it was given */
  def expr(e: Expr, name: String => String): String =
    import Expr.*
    // how tightly it holds: 1 a sum, 2 a product, 3 a power or a name
    def go(e: Expr): (Int, String) = e match
      case Var(n) => (if name(n).contains('/') then 2 else 3, name(n))
      case Num(v) if half.contains(v) => (3, "½")
      case Div(Num(a), Num(b)) if half.contains(a / b) => (3, "½")
      case Num(v) => (if v.signum < 0 then 1 else 3, v.show())
      case Add(a, b) => (1, s"${in(1, a)} + ${in(1, b)}")
      case Sub(Num(z), b) if z.isZero => (1, s"−${in(2, b)}")
      case Sub(a, b) => (1, s"${in(1, a)} − ${in(2, b)}")
      case Mul(_, _) | Div(_, _) =>
        // one fraction, however it was put together: numbers first, and what is divided by a half is doubled
        val (above, under) = fraction(e)
        val (halves, below) = under.partition(isHalf)
        val doubled = if halves.isEmpty then Vector.empty else Vector((1 << halves.size).toString)
        val (numbers, others) = above.partition { case Num(_) => true; case x => isHalf(x) }
        val top = doubled ++ (numbers ++ others).map(factor)
        val over = if top.isEmpty then "1" else top.mkString(" · ")
        if below.isEmpty then (if top.size > 1 then 2 else 3, over)
        else
          val by = if below.size == 1 then in(3, below.head) else below.map(factor).mkString("(", " · ", ")")
          (2, s"$over / $by")
      case Pow(a, k) => (3, whole(a) + power(k))
      case Sqrt(a) => (3, "√" + whole(a))
      case other => (3, other.toString)
    def isHalf(e: Expr) = e match
      case Num(v) => half.contains(v)
      case Div(Num(a), Num(b)) => half.contains(a / b)
      case _ => false
    def fraction(e: Expr): (Vector[Expr], Vector[Expr]) = e match
      case x if isHalf(x) => (Vector(x), Vector.empty)
      case Mul(a, b) => { val (p, q) = fraction(a); val (r, s) = fraction(b); (p ++ r, q ++ s) }
      case Div(a, b) => { val (p, q) = fraction(a); val (r, s) = fraction(b); (p ++ s, q ++ r) }
      case x => (Vector(x), Vector.empty)
    def in(least: Int, e: Expr): String = { val (l, s) = go(e); if l < least then s"($s)" else s }
    // a value with a unit of its own division, `50 km/h`, is one thing in a product
    def factor(e: Expr): String = e match { case Var(_) => in(3, e); case _ => in(2, e) }
    // what is raised is seen whole: a name of two words is in brackets
    def whole(e: Expr): String = { val s = in(3, e); if s.contains(' ') && !s.startsWith("(") then s"($s)" else s }
    go(e)._2

  private val below = "0123456789aehijklmnoprstuvx".zip("₀₁₂₃₄₅₆₇₈₉ₐₑₕᵢⱼₖₗₘₙₒₚᵣₛₜᵤᵥₓ").toMap
  private val index = "_([A-Za-z0-9]+)".r
  private val ratio = """\(([^()]*)\)/\(([^()]*)\)""".r

  /** a letter of a mathematical alphabet (𝐅, 𝒗) as the plain one: Unicode has them in a row, A–Z and a–z of each */
  private def plain(s: String): String =
    val out = StringBuilder()
    var i = 0
    while i < s.length do
      val c = s.codePointAt(i); val n = Character.charCount(c)
      val at = (c - 0x1d400) % 52
      out ++= (if c < 0x1d400 || c >= 0x1d6a4 then s.substring(i, i + n)
        else (if at < 26 then 'A' + at else 'a' + at - 26).toChar.toString)
      i += n
    out.toString

  /** a line as read from a page, in usual notation; none where what was read is no longer plain to a person */
  def line(words: String): Option[String] =
    var s = plain(words).replace("⋅", "·").replaceAll("\\s+", " ").replaceAll("\\s*\\.\\s*$", "").trim
    s = """\^\(?(\d)\)?""".r.replaceAllIn(s, m => raised(m.group(1).head - '0').toString)
    s = s.replace("Δ ", "Δ").replace("( ", "(").replace(" )", ")").replace("(1)/(2)", "½")
    s = ratio.replaceAllIn(s, m =>
      def side(t: String) = if t.contains(' ') then s"($t)" else t
      s"${side(m.group(1))}/${side(m.group(2))}")
    s = s.replaceAll("""/\((\w+)\)""", "/$1").replaceAll(" \\(t\\) =", "(t) =").replace(" - ", " − ").replace("∑ ", "∑")
    s = """\(\(([^()]*)\)\)""".r.replaceAllIn(s, m => s"(${m.group(1)})")
    // a chain `a = b = c`: its ends
    val sides = s.split(" = ")
    if sides.length > 2 then s = s"${sides.head} = ${sides.last}"
    // an index in small letters, where all of the line's have them
    if index.findAllMatchIn(s).forall(_.group(1).toLowerCase.forall(below.contains)) then
      s = index.replaceAllIn(s, m => m.group(1).toLowerCase.map(below))
    val known = " +−-=/().,·∑Δ√:_½" + raised + below.values.mkString
    Option.when(s.forall(c => c < 128 && c.isLetterOrDigit || known.contains(c)))(s)

  /** the clearest line of one page: a formula before a sentence, the shorter first */
  def clearest(from: Vector[Place]): Option[String] =
    from.flatMap(p => line(p.words)).sortBy(s => (!s.contains("="), s.length)).headOption

  /** a page by its title, with its licence where the site asks to be named; any other by its address */
  def source(url: String): String =
    val sites = Vector("wikipedia.org" -> "Wikipedia", "wikibooks.org" -> "Wikibooks",
      "wikiversity.org" -> "Wikiversity")
    sites.collectFirst { case (h, name) if url.contains(h + "/wiki/") =>
      val title = java.net.URLDecoder.decode(url.drop(url.indexOf("/wiki/") + 6).takeWhile(c => c != '#' && c != '?'),
        "UTF-8").replace('_', ' ').replace("/", " / ")
      s"$title — $name (CC BY-SA 4.0)" }.getOrElse(url)
