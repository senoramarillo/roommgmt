package com.spring.roommgmt.controller;

import com.spring.roommgmt.model.BuildingTestDataBuilder;
import com.spring.roommgmt.service.BuildingService;
import com.spring.roommgmt.service.exception.DuplicateKeyException;
import com.spring.roommgmt.service.exception.InvalidRequestException;
import com.spring.roommgmt.service.exception.ResourceConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BuildingControllerTest {

    private static final String VALID_BUILDING = """
            {
              "buildingNumber": "B-101",
              "description": "HQ",
              "publicAccess": true
            }
            """;


    private MockMvc mockMvc;

    @Mock
    private BuildingService mockedBuildingService;

    @InjectMocks
    private BuildingController buildingController;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(buildingController)
                .setControllerAdvice(new ExceptionController())
                .build();
    }

    @Test
    void whenFindAll_shouldReturnBuildingList() throws Exception {
        when(mockedBuildingService.findAll()).thenReturn(List.of(
                new BuildingTestDataBuilder().withId(1L).withBuildingNumber("Test 1").build(),
                new BuildingTestDataBuilder().withId(2L).withBuildingNumber("Test 2").build()
        ));

        mockMvc.perform(get("/buildings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value("1"))
                .andExpect(jsonPath("$[0].buildingNumber").value("Test 1"))
                .andExpect(jsonPath("$[1].id").value("2"))
                .andExpect(jsonPath("$[1].buildingNumber").value("Test 2"));
    }

    @Test
    void whenFindByBuildingNumber_shouldReturnBuilding() throws Exception {
        when(mockedBuildingService.findByBuildingNumber("B-101"))
                .thenReturn(Optional.of(new BuildingTestDataBuilder().withId(1L).withBuildingNumber("B-101").build()));

        mockMvc.perform(get("/buildings/B-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buildingNumber").value("B-101"));
    }

    @Test
    void whenCreateBuildingWithInvalidPayload_shouldReturnBadRequestWithValidationErrors() throws Exception {
        mockMvc.perform(post("/buildings")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "buildingNumber": "",
                                  "description": "HQ",
                                  "publicAccess": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.validationErrors.buildingNumber").exists());
    }

    @Test
    void whenBuildingNotFound_shouldReturnStructuredNotFoundError() throws Exception {
        when(mockedBuildingService.findByBuildingNumber("missing"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/buildings/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Building not found"))
                .andExpect(jsonPath("$.path").value("/buildings/missing"));
    }

    @Test
    void whenCreateBuilding_shouldReturnCreatedBuilding() throws Exception {
        when(mockedBuildingService.createNew(any()))
                .thenReturn(new BuildingTestDataBuilder().withId(7L).withBuildingNumber("B-101").build());

        mockMvc.perform(post("/buildings").contentType(APPLICATION_JSON).content(VALID_BUILDING))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.buildingNumber").value("B-101"));
    }

    @Test
    void whenCreateBuildingWithExistingNumber_shouldReturnConflict() throws Exception {
        when(mockedBuildingService.createNew(any()))
                .thenThrow(new DuplicateKeyException("A building with this building number already exists"));

        mockMvc.perform(post("/buildings").contentType(APPLICATION_JSON).content(VALID_BUILDING))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A building with this building number already exists"));
    }

    @Test
    void whenUpdateBuilding_shouldPassPathNumberToServiceAndReturnResult() throws Exception {
        when(mockedBuildingService.update(eq("B-101"), any()))
                .thenReturn(new BuildingTestDataBuilder().withBuildingNumber("B-101").withDescription("Renamed").build());

        mockMvc.perform(put("/buildings/B-101").contentType(APPLICATION_JSON).content(VALID_BUILDING))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Renamed"));
    }

    @Test
    void whenUpdateBuildingWithMismatchingNumber_shouldReturnBadRequest() throws Exception {
        when(mockedBuildingService.update(eq("OTHER"), any()))
                .thenThrow(new InvalidRequestException("Building number in path and payload must match"));

        mockMvc.perform(put("/buildings/OTHER").contentType(APPLICATION_JSON).content(VALID_BUILDING))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Building number in path and payload must match"));
    }

    @Test
    void whenDeleteBuilding_shouldReturnNoContent() throws Exception {
        mockMvc.perform(delete("/buildings/B-101"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(mockedBuildingService).delete("B-101");
    }

    @Test
    void whenDeleteBuildingWithRooms_shouldReturnConflict() throws Exception {
        doThrow(new ResourceConflictException("Building cannot be deleted while rooms still belong to it"))
                .when(mockedBuildingService).delete("B-101");

        mockMvc.perform(delete("/buildings/B-101"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Building cannot be deleted while rooms still belong to it"));
    }

    @Test
    void whenFindPublicBuildings_shouldNotBeMistakenForABuildingNumber() throws Exception {
        when(mockedBuildingService.findPublic())
                .thenReturn(List.of(new BuildingTestDataBuilder().withBuildingNumber("B-101").build()));

        mockMvc.perform(get("/buildings/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingNumber").value("B-101"));
    }
}
