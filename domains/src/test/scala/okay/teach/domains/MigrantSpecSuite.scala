package okay.teach.domains

import java.nio.file.Path

/** okay-migrant's areas as a domain (T27): the lines the reader is taught, word for word what the page weighs */
class MigrantSpecSuite extends munit.FunSuite:
  private val t = Teach.fromSpec(Path.of("examples/migrant.json"))

  test("six areas; an area's lines are one line, 'area: ' and its shown words"):
    assertEquals(t.meanings.size, 6)
    val m = t.read("area: pesel")
    assertEquals(okay.teach.Reader.lines(t.domain, t.data, "PESEL?", m), Vector("area: PESEL and the PESEL UKR status"))

  test("the sealed questions name only known areas, 8 an area"):
    val cs = Teach.cases(t, Path.of("examples/migrant.sealed.tsv"))
    assertEquals(cs.size, 48)
    assertEquals(cs.groupBy(_.meant).values.map(_.size).toSet, Set(8))
