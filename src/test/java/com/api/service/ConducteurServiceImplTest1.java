//package com.api.service;
//
//import com.api.dto.request.ConducteurRequestDTO;
//import com.api.dto.response.ConducteurResponseDTO;
//import com.api.entity.Conducteur;
//import com.api.mapper.ConducteurMapper;
//import com.api.repository.ConducteurRepository;
//import com.api.service.impl.ConducteurServiceImpl;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.Mock;
//import org.mockito.junit.jupiter.MockitoExtension;
//import org.springframework.test.context.junit.jupiter.SpringExtension;
//
//import java.util.Optional;
//
//import static org.mockito.Mockito.when;
//import static org.skyscreamer.jsonassert.JSONAssert.assertEquals;
//
//@ExtendWith(MockitoExtension.class)
//public class ConducteurServiceImplTest1 {
//    @Mock
//    private ConducteurRepository conducteurRepository;
//
//    @Mock
//    private ConducteurMapper mapper;
//
//    @injectMocks
//    private ConducteurServiceImpl service;
//
//    private Conducteur conducteur;
//
//
//    @BeforeEach
//    void setup(){
//       RequestDto = ConducteurRequestDTO.builder()
//               .nom("alami")
//               .prenom("whaidi")
//               .email("ahmed@email.com")
//               .numeroPermis("ABS3453")
//               .build();
//
//       Conducteur = Conducteur.build()
//               .id(1L)
//               .nom(RequestDto.getNom())
//               .prenom(RequestDto.getPrenom())
//               .email(RequestDto.getemail())
//               .telephone(RequestDto.getTelephone())
//               .numeroPermis(requestDTO.getNumberPermis())
//               .build();
//
//       ResponseDTO = CondcuteurResponseDTO.builder()
//               .nom("alami")
//               .prenom("whaidi")
//               .email("ahmed@email.com")
//               .numeroPermis("ABS3453")
//               .build();
//    }
//
//    @Test
//    void getConducteurByIdTest(){
//        ConducteurResponseDTO response = ConducteurResponseDTO.builder()
//                .id(1L).build();
//
//
//        when(ConducteurRepository.findById(1L).thenReturn(Optional.of(Conducteur)));
//        when(mapper.toResponseDTO(conducteur)).thenReturn(response);
//
//        ConducteurResponseDto resultat = service.getConducteurById(1L)
//                assertEquals(1l, resultat.getId());
//    }
//}
