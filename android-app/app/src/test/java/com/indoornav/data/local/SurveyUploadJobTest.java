package com.indoornav.data.local;

import org.junit.Test;
import static org.junit.Assert.*;

public class SurveyUploadJobTest {
    @Test public void requiresExactStringAcknowledgement() {
        assertTrue(SurveyUploadJob.confirmsUpload("a", "{\"clientUploadId\":\"a\"}"));
        assertFalse(SurveyUploadJob.confirmsUpload("a", "{\"clientUploadId\":\"b\"}"));
        assertFalse(SurveyUploadJob.confirmsUpload("a", "{}"));
        assertFalse(SurveyUploadJob.confirmsUpload("a", ""));
        assertFalse(SurveyUploadJob.confirmsUpload("123", "{\"clientUploadId\":123}"));
    }
}
