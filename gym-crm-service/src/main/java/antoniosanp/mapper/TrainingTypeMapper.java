package antoniosanp.mapper;

import antoniosanp.domain.TrainingType;
import antoniosanp.dto.response.TrainingTypeResponse;
import org.springframework.stereotype.Component;

@Component
public class TrainingTypeMapper {

    public TrainingTypeResponse toResponse(TrainingType trainingType) {
        return new TrainingTypeResponse(
                trainingType.getId(),
                trainingType.getTrainingTypeName()
        );
    }
}
