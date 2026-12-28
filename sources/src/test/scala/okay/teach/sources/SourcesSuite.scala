package okay.teach.sources

import java.time.LocalDate

class SourcesSuite extends munit.FunSuite:
  private val day = LocalDate.of(2026, 12, 28)
  private def math(inner: String) = Page.passages(s"<main><p>So <math>$inner</math> holds.</p></main>", "")._2.head.text

  test("a formula is a line a person would type: a fraction, a power, a root, an index"):
    val ke = "<mi>KE</mi><mo>=</mo><mfrac><mn>1</mn><mn>2</mn></mfrac><mi>m</mi><msup><mi>v</mi><mn>2</mn></msup>"
    assertEquals(math(ke), "So KE = (1)/(2) m v^(2) holds.")
    assertEquals(math("<msqrt><mn>2</mn><msub><mi>g</mi><mi>h</mi></msub></msqrt>"), "So sqrt(2 g_h) holds.")
    assertEquals(math("<msubsup><mi>v</mi><mrow><mi>f</mi></mrow><mn>2</mn></msubsup>"), "So v_f^(2) holds.")
    val letters = Page.passages("<p>E<sub>k</sub> = ½mv<sup>2</sup>, in m·s<sup>−1</sup></p>", "")._2.head.text
    assertEquals(letters, "E_k = ½mv^(2), in m·s^(-1)")
    // the copy in TeX is not said twice, a namespace is no other name
    assertEquals(math("<semantics><mrow><mi>x</mi></mrow><annotation>{\\displaystyle x}</annotation></semantics>"),
      "So x holds.")
    val named = Page.passages("<p>So <m:math><m:mfrac><m:mi>a</m:mi><m:mi>b</m:mi></m:mfrac></m:math></p>", "")
    assertEquals(named._2.head.text, "So (a)/(b)")

  test("passages are the text under headings; menus and scripts are not; an example is whole"):
    val (title, ps) = Page.passages("""<title>Work</title><nav>Menu</nav><main><h2>Law</h2><p>W = F d</p><p>Joules.</p>
      <div data-type="example"><h3>Pushing</h3><p>A 5 N force, 2 m.</p><h4>Solution</h4><p>10 J</p></div>
      <p>After.</p><script>bad()</script><h2>Next</h2><p>More<sup class="reference">[1]</sup>.</p></main>""", "")
    assertEquals(title, "Work")
    assertEquals(ps, Vector(Passage("Law", "W = F d\nJoules."), Passage("Law",
      "Pushing\nA 5 N force, 2 m.\nSolution\n10 J"), Passage("Law", "After."), Passage("Next", "More.")))

  test("a quote is in its passage letter for letter but for spaces; an invented or an empty one is not"):
    val p = Passage("h", "The work is\n10 J in all.")
    assert(p.has("work is 10 J"))
    assert(!p.has("work is 12 J"))
    assert(!p.has(" "))

  test("a page with nothing to read is refused with its reason"):
    val got = Source.read("http://x", "text/html", "<div id=app></div><script>draw()</script>".getBytes, day)
    assert(got.left.exists(_.contains("only 0 characters")), got)

  test("a PDF is read, a passage a page"):
    import org.apache.pdfbox.pdmodel.{PDDocument, PDPage, PDPageContentStream}
    import org.apache.pdfbox.pdmodel.font.{PDType1Font, Standard14Fonts}
    val doc = PDDocument()
    for n <- 1 to 2 do
      val page = PDPage(); doc.addPage(page)
      val s = PDPageContentStream(doc, page)
      s.beginText(); s.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 5); s.newLineAtOffset(20, 700)
      s.showText(s"Page $n says that pressure is force over area. " * 6); s.endText(); s.close()
    val out = java.io.ByteArrayOutputStream(); doc.save(out); doc.close()
    val got = Source.read("http://x/a.pdf", "application/octet-stream", out.toByteArray, day).toOption.get
    assertEquals(got.passages.map(_.heading), Vector("page 1", "page 2"))
    assert(got.where("Page 2 says that pressure").exists(_.heading == "page 2"))

  test("the links and what a person leaves out are told apart"):
    val text = "# a domain\nhttps://a.b/c-d\n- work\n\n-speed\n"
    assertEquals((Fetch.links(text), Fetch.left(text)), (Vector("https://a.b/c-d"), Set("work", "speed")))
