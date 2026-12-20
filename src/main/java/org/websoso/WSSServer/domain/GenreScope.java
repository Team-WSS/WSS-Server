package org.websoso.WSSServer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.websoso.WSSServer.domain.common.ContentType;

/**
 * 작품 유형별로 쓸 수 있는 장르 범위 (관리자 웹이 관리하는 genre_scope, 서버는 조회만 한다).
 */
@Entity
@Getter
@Table(name = "genre_scope")
@IdClass(GenreScope.GenreScopeId.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenreScope {

    @Id
    @Column(name = "genre_id")
    private Byte genreId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", columnDefinition = "varchar(16)")
    private ContentType contentType;

    /**
     * genre_scope 복합 키 (장르 ID, 작품 유형).
     */
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenreScopeId implements Serializable {

        private Byte genreId;
        private ContentType contentType;
    }
}
