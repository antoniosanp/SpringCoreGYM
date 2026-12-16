package antoniosanp.service;

import antoniosanp.dto.response.TrainingTypeResponse;
import antoniosanp.mapper.TrainingTypeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import antoniosanp.repository.TrainingTypeRepository;

import java.util.List;

@Service
public class TrainingTypeService {

    private static final Logger log = LoggerFactory.getLogger(TrainingTypeService.class);

    private final TrainingTypeRepository trainingTypeRepository;
    private final TrainingTypeMapper trainingTypeMapper;

    public TrainingTypeService(
            TrainingTypeRepository trainingTypeRepository,
            TrainingTypeMapper trainingTypeMapper
    ) {
        this.trainingTypeRepository = trainingTypeRepository;
        this.trainingTypeMapper = trainingTypeMapper;
    }

    @Transactional(readOnly = true)
    public List<TrainingTypeResponse> getAllTrainingTypes() {
        List<TrainingTypeResponse> types = trainingTypeRepository.findAllByOrderByIdAsc().stream()
                .map(trainingTypeMapper::toResponse)
                .toList();
        log.info("Fetched {} constant training types", types.size());
        return types;
    }
}
