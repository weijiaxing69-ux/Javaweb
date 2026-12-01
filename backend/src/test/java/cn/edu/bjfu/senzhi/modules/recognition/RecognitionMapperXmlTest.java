package cn.edu.bjfu.senzhi.modules.recognition;

import java.io.InputStream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RecognitionMapperXmlTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "mapper/recognition/FileRecordMapper.xml",
            "mapper/recognition/FileRelationMapper.xml",
            "mapper/recognition/SpeciesSampleMapper.xml",
            "mapper/recognition/ObservationMapper.xml",
            "mapper/recognition/ObservationSampleMapper.xml"
    })
    void parsesMapperXml(String resource) throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }
}
