package okay.teach.sources

class TermsSuite extends munit.FunSuite:
  private def page(body: String, head: String = "") = s"<html><head>$head</head><body>$body</body></html>"
  private def says(html: String, headers: (String, String)*) = Terms.forbids(html, headers.toMap.get)

  test("a page that forbids language models is not read; one that only speaks of them is"):
    assert(says(page("<p>P = F/A.</p><footer>This book may not be used in the training of large language models or " +
      "otherwise be ingested into large language models without prior written permission.</footer>")).nonEmpty)
    assert(says(page("<p>Our content must not be used to train AI.</p>")).nonEmpty)
    assertEquals(says(page("<p>Large language models are trained on text. They cannot count well.</p>")), None)
    assertEquals(says(page("<p>Text is available under the Creative Commons Attribution-ShareAlike License.</p>")), None)

  test("a mark in the head or the answer's header"):
    assert(says(page("", "<meta name=\"tdm-reservation\" content=\"1\">")).nonEmpty)
    assert(says(page(""), "x-robots-tag" -> "noindex, noai").nonEmpty)
    assertEquals(says(page(""), "x-robots-tag" -> "noindex"), None)
