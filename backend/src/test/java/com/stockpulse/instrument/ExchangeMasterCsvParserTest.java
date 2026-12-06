package com.stockpulse.instrument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockpulse.instrument.service.ExchangeMasterCsvParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExchangeMasterCsvParserTest {

    private final ExchangeMasterCsvParser parser = new ExchangeMasterCsvParser();

    @Test
    void parsesNseSecuritiesMasterFormat() {
        String csv = """
                SYMBOL,NAME OF COMPANY,SERIES,DATE OF LISTING,PAID UP VALUE,MARKET LOT,ISIN NUMBER,FACE VALUE
                RELIANCE,"Reliance Industries, Limited",EQ,02-Jan-1995,10,1,INE002A01018,10
                TCS, Tata Consultancy Services Limited ,EQ,25-Aug-2004,1,1,INE467B01029,1
                XYZ,Non-equity series,XC,01-Jan-2020,10,1,INE999Z01011,10
                BAD,Missing valid isin,EQ,01-Jan-2020,10,1,NOTANISIN,10
                """;
        List<ExchangeMasterCsvParser.Row> rows = parser.parse(csv);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).symbol()).isEqualTo("RELIANCE");
        assertThat(rows.get(0).name()).isEqualTo("Reliance Industries, Limited");
        assertThat(rows.get(0).isin()).isEqualTo("INE002A01018");
        assertThat(rows.get(1).symbol()).isEqualTo("TCS");
        assertThat(rows.get(1).isin()).isEqualTo("INE467B01029");
    }

    @Test
    void parsesBseEquityMasterFormat() {
        String csv = """
                SC_CODE,SC_NAME,SC_GROUP,SC_TYPE,SC_ISIN
                500325,RELIANCE INDUSTRIES LTD,A,EQ,INE002A01018
                532540,TATA CONSULTANCY SERV LTDS,B,EQ,INE467B01029
                """;
        List<ExchangeMasterCsvParser.Row> rows = parser.parse(csv);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).symbol()).isEqualTo("500325");
        assertThat(rows.get(0).isin()).isEqualTo("INE002A01018");
    }

    @Test
    void rejectsUnrecognizedHeader() {
        assertThatThrownBy(() -> parser.parse("FOO,BAR\n1,2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unrecognized master file");
    }

    @Test
    void blankInputYieldsNoRows() {
        assertThat(parser.parse("")).isEmpty();
        assertThat(parser.parse(null)).isEmpty();
    }
}
