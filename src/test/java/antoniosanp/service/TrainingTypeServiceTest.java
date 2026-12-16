package antoniosanp.service;

import antoniosanp.domain.TrainingType;
import antoniosanp.dto.response.TrainingTypeResponse;
import antoniosanp.mapper.TrainingTypeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import antoniosanp.repository.TrainingTypeRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainingTypeServiceTest {

    @Mock
    private TrainingTypeRepository trainingTypeRepository;

    @Test
    void getAllTrainingTypes_shouldReturnMappedConstantTypes() {
        when(trainingTypeRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                new TrainingType(1L, "FITNESS"),
                new TrainingType(2L, "YOGA")
        ));

        TrainingTypeService service = new TrainingTypeService(trainingTypeRepository, new TrainingTypeMapper());
        List<TrainingTypeResponse> result = service.getAllTrainingTypes();

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).trainingTypeId());
        assertEquals("FITNESS", result.get(0).trainingType());
        assertEquals("YOGA", result.get(1).trainingType());
    }
}
