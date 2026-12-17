package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.support.Users;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OwnerServiceImportIT {

    private static final String HEADER = "name;categoria;preco;duracao_minutos;descricao;sinal;cor;ativo;ordem\n";

    @Autowired
    MockMvc mvc;

    @Autowired
    CatalogService catalog;

    private static MockMultipartFile csv(String text) {
        return new MockMultipartFile("file", "servicos.csv", "text/csv", text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void previewReportsEveryRowAndSavesNothing() throws Exception {
        String file = HEADER
                + "\"Knotless - Medium, Small\";Knotless;450;240;Desc;100;#a8578f;sim;10\n"
                + ";;10;60;;;;;\n";

        mvc.perform(multipart("/api/owner/services/import/preview").file(csv(file)).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.validRows").value(1))
                .andExpect(jsonPath("$.invalidRows").value(1))
                .andExpect(jsonPath("$.rows[0].slug").value("knotless-medium-small"))
                .andExpect(jsonPath("$.rows[0].priceCents").value(45000))
                .andExpect(jsonPath("$.rows[1].valid").value(false))
                .andExpect(jsonPath("$.rows[1].errors[0]").value("Nome é obrigatório."));

        assertThat(catalog.listAll()).isEmpty();
    }

    @Test
    void importCreatesValidRowsThroughTheCatalogAndSkipsTheRest() throws Exception {
        catalog.create(new ServiceCommand("Existing", "existing", null, 60, 1000, "PLN", "#c2410c", true));
        String file = HEADER
                + "\"Knotless - Medium, Small\";Knotless;450;240;Desc;100;;sim;10\n"
                + "\"Boho - Long, Large\";Boho;600,50;300;;;;não;20\n"
                + "Existing;;10;60;;;;;\n"
                + "Bad duration;;10;abc;;;;;\n"
                + "\"Twist - Short, Small\";Twist;350;180;;;;;\n";

        mvc.perform(multipart("/api/owner/services/import").file(csv(file)).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(3))
                .andExpect(jsonPath("$.skippedCount").value(2))
                .andExpect(jsonPath("$.created[0].slug").value("knotless-medium-small"))
                .andExpect(jsonPath("$.skipped[0].rowNumber").value(4))
                .andExpect(jsonPath("$.skipped[0].errors[0]").value("Já existe um serviço com o slug 'existing'."))
                .andExpect(jsonPath("$.skipped[1].errors[0]").value(containsString("Duração inválida")));

        mvc.perform(get("/api/owner/services").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[?(@.slug=='knotless-medium-small')].sortOrder").value(10))
                .andExpect(jsonPath("$[?(@.slug=='knotless-medium-small')].color").value("#a8578f"))
                .andExpect(jsonPath("$[?(@.slug=='knotless-medium-small')].depositCents").value(10000))
                .andExpect(jsonPath("$[?(@.slug=='boho-long-large')].priceCents").value(60050))
                .andExpect(jsonPath("$[?(@.slug=='boho-long-large')].active").value(false))
                .andExpect(jsonPath("$[?(@.slug=='boho-long-large')].color").value("#d97706"))
                .andExpect(jsonPath("$[?(@.slug=='twist-short-small')].sortOrder").value(21));

        mvc.perform(get("/api/public/services")).andExpect(jsonPath("$[*].slug").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("boho-long-large"))));
    }

    @Test
    void importingTheSameFileTwiceCreatesNothingTheSecondTime() throws Exception {
        String file = HEADER + "A one;;10;30;;;;;\n";

        mvc.perform(multipart("/api/owner/services/import").file(csv(file)).with(Users.owner()))
                .andExpect(jsonPath("$.createdCount").value(1));
        mvc.perform(multipart("/api/owner/services/import").file(csv(file)).with(Users.owner()))
                .andExpect(jsonPath("$.createdCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(1));
    }

    @Test
    void readsCommaSeparatedUtf8AndWindows1250Files() throws Exception {
        String comma = "name,preco,duracao_minutos\n\"Warkocze, długie\",\"1 200,50\",120\n";
        mvc.perform(multipart("/api/owner/services/import/preview").file(csv(comma)).with(Users.owner()))
                .andExpect(jsonPath("$.rows[0].name").value("Warkocze, długie"))
                .andExpect(jsonPath("$.rows[0].priceCents").value(120050))
                .andExpect(jsonPath("$.rows[0].slug").value("warkocze-dlugie"));

        MockMultipartFile legacy = new MockMultipartFile("file", "stary.csv", "text/csv",
                "name;preco;duracao_minutos\nŁódź żółć;10;30\n".getBytes(Charset.forName("windows-1250")));
        mvc.perform(multipart("/api/owner/services/import/preview").file(legacy).with(Users.owner()))
                .andExpect(jsonPath("$.rows[0].name").value("Łódź żółć"));
    }

    @Test
    void readsAnXlsxFileWithNumericCells() throws Exception {
        byte[] xlsx;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Serviços");
            Row header = sheet.createRow(0);
            String[] names = {"name", "categoria", "preco", "duracao_minutos", "sinal", "ativo", "ordem"};
            for (int i = 0; i < names.length; i++) {
                header.createCell(i).setCellValue(names[i]);
            }
            Row row = sheet.createRow(2);
            row.createCell(0).setCellValue("Cornrows - Medium, Large");
            row.createCell(1).setCellValue("Cornrows");
            row.createCell(2).setCellValue(250.5);
            row.createCell(3).setCellValue(120);
            row.createCell(4).setCellValue(50);
            row.createCell(5).setCellValue(true);
            row.createCell(6).setCellValue(40);
            workbook.write(out);
            xlsx = out.toByteArray();
        }
        MockMultipartFile file = new MockMultipartFile("file", "servicos.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        mvc.perform(multipart("/api/owner/services/import").file(file).with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(1))
                .andExpect(jsonPath("$.created[0].rowNumber").value(3));
        mvc.perform(get("/api/owner/services").with(Users.owner()))
                .andExpect(jsonPath("$[0].priceCents").value(25050))
                .andExpect(jsonPath("$[0].depositCents").value(5000))
                .andExpect(jsonPath("$[0].color").value("#16a34a"))
                .andExpect(jsonPath("$[0].sortOrder").value(40));
    }

    @Test
    void badUploadsAreRejectedWithAMessage() throws Exception {
        mvc.perform(multipart("/api/owner/services/import").file(new MockMultipartFile("file", "x.pdf", "application/pdf", "x".getBytes())).with(Users.owner()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(".csv ou .xlsx")));
        mvc.perform(multipart("/api/owner/services/import").file(new MockMultipartFile("file", "x.csv", "text/csv", new byte[0])).with(Users.owner()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/owner/services/import").file(csv("name;preco\nA;10\n")).with(Users.owner()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("duracao_minutos")));
        mvc.perform(multipart("/api/owner/services/import").file(new MockMultipartFile("file", "x.xlsx", "application/octet-stream", "not a zip".getBytes())).with(Users.owner()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/owner/services/import").with(Users.owner()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theTemplateIsDownloadableAndImportsCleanly() throws Exception {
        byte[] template = mvc.perform(get("/api/owner/services/import/template").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("modelo-servicos.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsByteArray();

        mvc.perform(multipart("/api/owner/services/import").file(new MockMultipartFile("file", "modelo-servicos.csv", "text/csv", template)).with(Users.owner()))
                .andExpect(jsonPath("$.createdCount").value(4))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andExpect(jsonPath("$.ignoredColumns", hasSize(0)));
    }

    @Test
    void onlyTheOwnerCanImport() throws Exception {
        mvc.perform(multipart("/api/owner/services/import/preview").file(csv(HEADER)).with(Users.customer())).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/owner/services/import").file(csv(HEADER))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/owner/services/import/template")).andExpect(status().isUnauthorized());
    }
}
