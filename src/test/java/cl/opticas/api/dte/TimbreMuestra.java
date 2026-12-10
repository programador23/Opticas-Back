package cl.opticas.api.dte;

/** TED de muestra con la estructura y el largo de uno real. Uso en pruebas. */
final class TimbreMuestra {

    private TimbreMuestra() {
    }

    /**
     * TED corto: razon social e item breves.
     *
     * <p>Sirve para el caso facil, el que se veia bien incluso con el
     * algoritmo anterior.
     */
    static String xml() {
        return "<TED version=\"1.0\"><DD><RE>76269769-6</RE><TD>39</TD><F>12345</F>"
                + "<FE>2026-12-09</FE><RR>12345678-5</RR>"
                + "<RSR>MARIA FERNANDA GONZALEZ ROJAS</RSR><MNT>89900</MNT>"
                + "<IT1>ARMAZON RAY BAN RB5154 CLUBMASTER NEGRO</IT1><CAF version=\"1.0\">"
                + "<DA><RE>76269769-6</RE><RS>VISION CLARA SPA</RS><TD>39</TD>"
                + "<RNG><D>1</D><H>500</H></RNG><FA>2026-11-01</FA>"
                + "<RSAPK><M>2zPVSdPmWYUwCmsL1MGbx4TGnFMbYrRXqJKfHAWm2sqqbEhhXxWFsSrJgPdv"
                + "1aQJdVZk9pLM4NvB7cWxY2eRfT6uH8sK3jQpZm5nLbGdAoiEwUyXrCt</M>"
                + "<E>AQAB</E></RSAPK><IDK>100</IDK></DA>"
                + "<FRMA algoritmo=\"SHA1withRSA\">"
                + "Q2FsaWZvcm5pYS1kZWwtY2FmLWRlLXBydWViYS1zaW11bGFkYS1wYXJhLWltcHJlc2lvbg==</FRMA>"
                + "</CAF><TSTED>2026-12-09T22:08:37</TSTED></DD>"
                + "<FRMT algoritmo=\"SHA1withRSA\">"
                + "VGVzdC1kZS10aW1icmUtZWxlY3Ryb25pY28tc2ltdWxhZG8tcGFyYS1wcnVlYmFzLWRlLWltcHJl"
                + "c2lvbiBlbi10ZXJtaWNhLWRlLW9jaGVudGEtbWlsaW1ldHJvcw==</FRMT></TED>";
    }

    /**
     * TED del largo real de una boleta emitida: 1.042 caracteres.
     *
     * <p>Este es el caso que hay que aguantar, y el que el fixture anterior no
     * cubria: medía 982 caracteres cuando su Javadoc decia 957, y por eso la
     * prueba de geometria pasaba mientras la produccion fallaba.
     *
     * <p>Los largos no son inventados, salen del instructivo del SII:
     * <ul>
     *   <li>{@code RSR} (razon social del receptor) e {@code IT1} (descripcion
     *       del primer item) se truncan a 40 caracteres;</li>
     *   <li>el CAF trae la llave publica RSA del emisor en {@code M}, y una RSA
     *       de 1024 bits ocupa 172 caracteres en base64;</li>
     *   <li>{@code FRMA} (firma del CAF) y {@code FRMT} (firma del TED) son
     *       otras dos firmas de 172 caracteres cada una.</li>
     * </ul>
     *
     * <p>Con esos cinco campos en su maximo el TED llega a 1.042 caracteres, y
     * ese largo <b>no entra</b> con compactacion BYTE y nivel de correccion 5:
     * el techo de BYTE son 1.035 caracteres, y por eso la emision fallaba con
     * "el timbre electronico no entra legible". Con compactacion AUTO el techo
     * sube a ~1.206 y la boleta se imprime.
     */
    static String largo() {
        // 40 caracteres, como los trunca el SII.
        String razonSocial = "MARIA FERNANDA GONZALEZ ROJAS PENA Y CIA";
        String item = "LENTE OFTALMICO MONOFOCAL ANTIRREFLEJO";
        // Las tres cadenas RSA de 1024 bits en base64: 172 caracteres cada una.
        String modulo = "2zPVSdPmWYUwCmsL1MGbx4TGnFMbYrRXqJKfHAWm2sqqbEhhXxWFsSrJgPdv"
                + "1aQJdVZk9pLM4NvB7cWxY2eRfT6uH8sK3jQpZm5nLbGdAoiEwUyXrCt"
                + "QmFzZTY0LXJlYWwtZGVsLW1vZHVsby1SU0EtMTAyNC1iaXRzLWRlbC1jZ";
        String frma = "ZmlybWEtZGVsLWNhZi1kZWwtc2lpLWRlLWNoaWxlLTEwMjQtYml0cy1lbi1i"
                + "YXNlNjQtcXVlLW9jdXBhLTE3Mi1jYXJhY3RlcmVzLWVuLXRvdGFsLXBhcmEt"
                + "dW5hLWJvbGV0YQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
        String frmt = "ZmlybWEtZGVsLXRlZC1kZWwtc2lpLWRlLWNoaWxlLTEwMjQtYml0cy1lbi1i"
                + "YXNlNjQtcXVlLW9jdXBhLTE3Mi1jYXJhY3RlcmVzLWVuLXRvdGFsLXBhcmEt"
                + "dW5hLWJvbGV0YQBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB";
        return "<TED version=\"1.0\"><DD><RE>76543210-3</RE><TD>39</TD><F>2</F>"
                + "<FE>2026-12-09</FE><RR>12345678-5</RR>"
                + "<RSR>" + razonSocial + "</RSR><MNT>119800</MNT>"
                + "<IT1>" + item + "</IT1><CAF version=\"1.0\">"
                + "<DA><RE>76543210-3</RE><RS>Optica Vision Clara SpA</RS><TD>39</TD>"
                + "<RNG><D>1</D><H>500</H></RNG><FA>2026-11-01</FA>"
                + "<RSAPK><M>" + modulo + "</M>"
                + "<E>AQAB</E></RSAPK><IDK>100</IDK></DA>"
                + "<FRMA algoritmo=\"SHA1withRSA\">" + frma + "</FRMA></CAF>"
                + "<TSTED>2026-12-09T23:12:07</TSTED></DD>"
                + "<FRMT algoritmo=\"SHA1withRSA\">" + frmt + "</FRMT></TED>";
    }

    /**
     * TED de 1.131 caracteres: el largo real de una boleta con razon social,
     * item y direccion extensos.
     *
     * <p>Este largo <b>no entra</b> en el PDF417 con nivel de correccion 5 en
     * ninguna cantidad de columnas ni compactacion: el encoder responde
     * "message too big". Antes de que {@link ServicioTimbre} bajara el nivel de
     * correccion, la boleta no se podia imprimir (HTTP 409). Es el caso que
     * cubre el respaldo de {@code NIVELES_CORRECCION}.
     */
    static String muyLargo() {
        String razonSocial = "MARIA FERNANDA GONZALEZ ROJAS PEREZ SOTO E HIJOS";
        String item = "ARMAZON RAY BAN RB5154 CRISTALES MONOFOCALES ANTIREFLEJO "
                + "TRATAMIENTO ENDURECIDO FOTOCROMATICO ESTUCHE PANO GARANTIA";
        String modulo = "2zPVSdPmWYUwCmsL1MGbx4TGnFMbYrRXqJKfHAWm2sqqbEhhXxWFsSrJgPdv"
                + "1aQJdVZk9pLM4NvB7cWxY2eRfT6uH8sK3jQpZm5nLbGdAoiEwUyXrCt"
                + "QmFzZTY0LXJlYWwtZGVsLW1vZHVsby1SU0EtMTAyNC1iaXRzLWRlbC1jZ";
        String frma = "ZmlybWEtZGVsLWNhZi1kZWwtc2lpLWRlLWNoaWxlLTEwMjQtYml0cy1lbi1i"
                + "YXNlNjQtcXVlLW9jdXBhLTE3Mi1jYXJhY3RlcmVzLWVuLXRvdGFsLXBhcmEt"
                + "dW5hLWJvbGV0YQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
        String frmt = "ZmlybWEtZGVsLXRlZC1kZWwtc2lpLWRlLWNoaWxlLTEwMjQtYml0cy1lbi1i"
                + "YXNlNjQtcXVlLW9jdXBhLTE3Mi1jYXJhY3RlcmVzLWVuLXRvdGFsLXBhcmEt"
                + "dW5hLWJvbGV0YQBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB";
        return "<TED version=\"1.0\"><DD><RE>76543210-3</RE><TD>39</TD><F>5</F>"
                + "<FE>2026-12-10</FE><RR>12345678-5</RR>"
                + "<RSR>" + razonSocial + "</RSR><MNT>169900</MNT>"
                + "<IT1>" + item + "</IT1><CAF version=\"1.0\">"
                + "<DA><RE>76543210-3</RE><RS>Optica Vision Clara SpA</RS><TD>39</TD>"
                + "<RNG><D>1</D><H>500</H></RNG><FA>2026-11-01</FA>"
                + "<RSAPK><M>" + modulo + "</M>"
                + "<E>AQAB</E></RSAPK><IDK>100</IDK></DA>"
                + "<FRMA algoritmo=\"SHA1withRSA\">" + frma + "</FRMA></CAF>"
                + "<TSTED>2026-12-10T17:37:00</TSTED></DD>"
                + "<FRMT algoritmo=\"SHA1withRSA\">" + frmt + "</FRMT></TED>";
    }
}