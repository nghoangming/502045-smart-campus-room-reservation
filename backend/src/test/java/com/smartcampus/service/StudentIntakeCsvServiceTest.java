package com.smartcampus.service;

import com.smartcampus.auth.AccessService;
import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StudentIntakeCsvServiceTest {
    private final Map<String, String> faculties = Map.of(
            "luat", "I",
            "cong nghe thong tin", "A");

    private JdbcTemplate jdbc;
    private AccessService access;
    private StudentIntakeService intake;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        access = mock(AccessService.class);
        intake = mock(StudentIntakeService.class);
        doNothing().when(access).requireRole(77L, "ADMIN");
    }

    private StudentIntakeCsvService service() {
        return new StudentIntakeCsvService(intake, access, jdbc);
    }

    private MockMultipartFile csv(String contents) {
        return new MockMultipartFile("file", "form.csv", "text/csv", contents.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void stubFaculties() throws Exception {
        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(1);
            for (String[] faculty : new String[][] {{"A", "Công nghệ thông tin"}, {"I", "Luật"}}) {
                ResultSet row = mock(ResultSet.class);
                when(row.getString(1)).thenReturn(faculty[0]);
                when(row.getString(2)).thenReturn(faculty[1]);
                handler.processRow(row);
            }
            return null;
        }).when(jdbc).query(eq("SELECT faculty_code, faculty_name FROM faculties"), any(RowCallbackHandler.class));
    }

    @Test
    void acceptsGoogleFormFacultyNameAndExistingCodeFormat() {
        assertEquals("I", StudentIntakeCsvService.facultyCode("Luật", faculties));
        assertEquals("I", StudentIntakeCsvService.facultyCode("I - Luật", faculties));
        assertEquals("A", StudentIntakeCsvService.facultyCode("Công nghệ thông tin", faculties));
    }

    @Test
    void rejectsUnknownOrMismatchedFaculty() {
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.facultyCode("Khoa không tồn tại", faculties));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.facultyCode("A - Luật", faculties));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.facultyCode("Q", faculties));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.facultyCode("I - Công nghệ thông tin", faculties));
        assertEquals("I", StudentIntakeCsvService.facultyCode("i", faculties));
    }

    @Test
    void readsCohortYearFromGoogleForm() {
        assertEquals(2023, StudentIntakeCsvService.parseEntryYear("2023"));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.parseEntryYear("23"));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.parseEntryYear("1999"));
        assertThrows(IllegalArgumentException.class,
                () -> StudentIntakeCsvService.parseEntryYear("2099"));
        assertEquals(java.time.LocalDate.now().getYear(),
                StudentIntakeCsvService.parseEntryYear(Integer.toString(java.time.LocalDate.now().getYear())));
    }

    @Test
    void importsGoogleFormRowAndCreatesAccountImmediately() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate() {
            @Override public void query(String sql, RowCallbackHandler handler) {
                ResultSet row = (ResultSet) Proxy.newProxyInstance(ResultSet.class.getClassLoader(),
                        new Class<?>[] { ResultSet.class }, (proxy, method, args) -> {
                            if (method.getName().equals("getString"))
                                return ((int) args[0]) == 1 ? "I" : "Luật";
                            throw new UnsupportedOperationException(method.getName());
                        });
                try { handler.processRow(row); }
                catch (java.sql.SQLException ex) { throw new RuntimeException(ex); }
            }
        };
        AccessService access = new AccessService(jdbc) {
            @Override public void requireRole(Long userId, String role) {
                assertEquals(1L, userId);
                assertEquals("ADMIN", role);
            }
        };
        AtomicReference<StudentIntakeService.Submission> submitted = new AtomicReference<>();
        StudentIntakeService intake = new StudentIntakeService(jdbc, null, "smartcampus.test") {
            @Override public Created register(Submission form, Long adminId) {
                submitted.set(form);
                var saved = new Intake(7L, form.name(), form.phone(), form.birthDate(), form.gender(),
                        form.personalEmail(), "I", "Luật", 2023, "APPROVED", 12L, null);
                return new Created(saved, "SI2300001", "si2300001@smartcampus.test");
            }
        };
        var file = new MockMultipartFile("file", "form.csv", "text/csv", (
                "Dấu thời gian,Họ và tên,Số điện thoại,Ngày sinh,Giới tính,Email cá nhân,Khoa,Năm vào trường\n"
                + "09/11/2026 14:41:31,Nguyễn Văn Tâm,0000000000,11/11/2005,Nam,nvtam000@gmail.com,Luật,2023\n"
        ).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var result = new StudentIntakeCsvService(intake, access, jdbc).importFile(file, 1L);
        assertEquals(1, result.imported());
        assertEquals(0, result.failed());
        assertEquals("SI2300001", result.rows().getFirst().code());
        assertEquals("si2300001@smartcampus.test", result.rows().getFirst().schoolEmail());
        assertEquals("I", submitted.get().facultyCode());
        assertEquals(2023, submitted.get().entryYear());
        assertEquals(LocalDate.of(2005, 11, 11), submitted.get().birthDate());
    }

    @Test
    void importsQuotedRowsAndCollectsIndependentRowErrors() throws Exception {
        stubFaculties();
        var importedForms = new java.util.ArrayList<StudentIntakeService.Submission>();
        when(intake.register(any(StudentIntakeService.Submission.class), eq(77L))).thenAnswer(invocation -> {
            StudentIntakeService.Submission form = invocation.getArgument(0);
            importedForms.add(form);
            if (form.personalEmail().startsWith("response"))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "email already used");
            if (form.personalEmail().startsWith("invalid")) throw new IllegalArgumentException("invalid intake");
            var saved = new StudentIntakeService.Intake(8L, form.name(), form.phone(), form.birthDate(), form.gender(),
                    form.personalEmail(), form.facultyCode(), "faculty", form.entryYear(), "APPROVED", 12L,
                    OffsetDateTime.parse("2026-01-01T00:00:00Z"));
            return new StudentIntakeService.Created(saved, "SA2500008", "sa2500008@school.test");
        });
        String contents = "\uFEFFDấu thời gian,Họ và tên,Số điện thoại,Ngày sinh,Giới tính,Email cá nhân,Khoa,Năm vào trường\r\n"
                + "09/11/2026,\"Nguyễn,\n\"\"Văn\"\"\",0900000000,11/11/2005,Nam,first@test.local,A - Công nghệ thông tin,2025\r\n"
                + "time,Wrong columns,0900000000,11/11/2005,Nam,mismatch@test.local,Luật\r\n"
                + "time,Duplicate,0900000000,11/11/2005,Nam,first@test.local,Luật,2025\r\n"
                + "time,Bad gender,0900000000,11/11/2005,unknown,gender@test.local,Luật,2025\r\n"
                + "time,Bad date,0900000000,31/13/2005,Nam,date@test.local,Luật,2025\r\n"
                + "time,Bad year,0900000000,11/11/2005,Nam,year@test.local,Luật,99\r\n"
                + "time,Bad faculty,0900000000,11/11/2005,Nam,faculty@test.local,Unknown,2025\r\n"
                + "time,Rejected,0900000000,11/11/2005,Nam,response@test.local,Luật,2025\r\n"
                + "time,Invalid,0900000000,11/11/2005,Nam,invalid@test.local,Luật,2025\r\n"
                + "time,Female,0900000000,2005-11-11,nu,female@test.local,I,2025";

        var result = service().importFile(csv(contents), 77L);

        assertEquals(10, result.total());
        assertEquals(2, result.imported());
        assertEquals(8, result.failed());
        assertEquals("Nguyễn,\n\"Văn\"", result.rows().getFirst().name());
        assertEquals("A", importedForms.getFirst().facultyCode());
        assertEquals("FEMALE", importedForms.getLast().gender());
        assertEquals("Số cột không khớp tiêu đề.", result.rows().get(1).error());
        assertEquals("Email cá nhân bị lặp trong file.", result.rows().get(2).error());
        assertEquals("email already used", result.rows().get(7).error());
        assertEquals("invalid intake", result.rows().get(8).error());
        verify(access).requireRole(77L, "ADMIN");
    }

    @Test
    void rejectsInvalidFilesHeadersAndCsvSyntax() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(null, 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv(""), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv("only,one,header\nvalue"), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv("\"broken\n"), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv("a\"b,c\n"), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv("\"closed\"x,other\n"), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(new MockMultipartFile("file", "large.csv", "text/csv", new byte[1024 * 1024 + 1]), 77L))
                .getStatusCode());

        String header = "Họ và tên,Số điện thoại,Ngày sinh,Giới tính,Email cá nhân,Khoa,Năm vào trường";
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv(header + "\n"), 77L)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv("Họ và tên,Số điện thoại,Ngày sinh,Giới tính,Email cá nhân,Khoa,Năm vào trường\n"), 77L))
                .getStatusCode());

        String fullHeader = "Họ và tên,Số điện thoại,Ngày sinh,Giới tính,Email cá nhân,Khoa,Năm vào trường";
        StringBuilder manyRows = new StringBuilder(fullHeader).append('\n');
        for (int i = 0; i < 501; i++) manyRows.append("Name,0900000000,2000-01-01,Nam,").append(i)
                .append("@test.local,Luật,2025\n");
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service().importFile(csv(manyRows.toString()), 77L)).getStatusCode());
    }
}
