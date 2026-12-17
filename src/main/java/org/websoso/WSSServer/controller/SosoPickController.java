package org.websoso.WSSServer.controller;

import static org.springframework.http.HttpStatus.OK;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.websoso.WSSServer.domain.common.ContentTypeFilter;
import org.websoso.WSSServer.dto.sosoPick.SosoPickGetResponse;
import org.websoso.WSSServer.service.SosoPickService;

@RestController
@RequestMapping("/soso-picks")
@RequiredArgsConstructor
public class SosoPickController {

    private final SosoPickService sosoPickService;

    /**
     * 소소픽 조회 API. contentType(NOVEL, WEBTOON, ALL)을 생략하면 소설만 조회한다.
     */
    @GetMapping
    public ResponseEntity<SosoPickGetResponse> getSosoPick(
            @RequestParam(required = false) ContentTypeFilter contentType) {
        return ResponseEntity
                .status(OK)
                .body(sosoPickService.getSosoPick(ContentTypeFilter.toContentTypes(contentType)));
    }
}
