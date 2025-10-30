package com.FIIS.peliculas.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import com.FIIS.peliculas.entities.Pelicula;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
public interface IPeliculaRepository extends JpaRepository<Pelicula, Long> {
	 Page<Pelicula> findByNombreContainingIgnoreCase(String q, Pageable pageable);

	 Page<Pelicula> findByNombreContainingIgnoreCaseAndGeneroId(String q, Long generoId, Pageable pageable);
}