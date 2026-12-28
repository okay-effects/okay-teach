package okay.teach.sources

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper

/** A PDF AS PASSAGES, one a page. Its formulas are letters at places: a power may come as a plain figure, so what is
 * read
 * from it is judged as anything else is */
object Pdf:
  def passages(body: Array[Byte]): (String, Vector[Passage]) =
    val doc = Loader.loadPDF(body)
    try
      val cut = PDFTextStripper()
      cut.setSortByPosition(true)
      val pages = Vector.tabulate(doc.getNumberOfPages) { i =>
        cut.setStartPage(i + 1); cut.setEndPage(i + 1)
        Passage(s"page ${i + 1}", cut.getText(doc).linesIterator.map(_.trim).filter(_.nonEmpty).mkString("\n")) }
      (Option(doc.getDocumentInformation.getTitle).getOrElse(""), pages.filter(_.text.nonEmpty))
    finally doc.close()
