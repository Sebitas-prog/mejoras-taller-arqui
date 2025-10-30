package com.FIIS.peliculas.controllers;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.Arrays;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.data.domain.Page;

import com.FIIS.peliculas.services.PeliculaService;
import com.FIIS.peliculas.entities.Actor;
import com.FIIS.peliculas.entities.Pelicula;
import com.FIIS.peliculas.services.IActorService;
import com.FIIS.peliculas.services.IArchivoService;
import com.FIIS.peliculas.services.IGeneroService;
import com.FIIS.peliculas.services.IPeliculaService;

import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class PeliculaController {

    private final IPeliculaService service;
    private final IGeneroService generoService;
    private final IActorService actorService;
    private final IArchivoService archivoService;

    public PeliculaController(
            IPeliculaService service,
            IGeneroService generoService,
            IActorService actorService,
            IArchivoService archivoService) {
        this.service = service;
        this.generoService = generoService;
        this.actorService = actorService;
        this.archivoService = archivoService;
    }

    // --------- CREAR ----------
    @GetMapping("/pelicula")
    public String crear(Model model) {
        Pelicula pelicula = new Pelicula();
        model.addAttribute("pelicula", pelicula);
        model.addAttribute("generos", generoService.findAll());
        model.addAttribute("actores", actorService.findAll());
        model.addAttribute("titulo", "Nueva Película");
        return "pelicula";
    }

    // --------- EDITAR ----------
    @GetMapping("/pelicula/{id}")
    public String editar(@PathVariable(name = "id") long id, Model model) {
        Pelicula pelicula = service.findById(id);

        String ids = "";
        if (pelicula.getProtagonistas() != null && !pelicula.getProtagonistas().isEmpty()) {
            ids = pelicula.getProtagonistas()
                    .stream()
                    .map(a -> a.getId().toString())
                    .collect(Collectors.joining(","));
        }

        model.addAttribute("pelicula", pelicula);
        model.addAttribute("ids", ids);
        model.addAttribute("generos", generoService.findAll());
        model.addAttribute("actores", actorService.findAll());
        model.addAttribute("titulo", "Editar Película");
        return "pelicula";
    }

    // --------- GUARDAR (CREATE/UPDATE) ----------
    @PostMapping("/pelicula")
    public String guardar(@Valid Pelicula pelicula,
                          BindingResult br,
                          @ModelAttribute(name = "idsActores") String ids,
                          Model model,
                          @RequestParam(value = "archivo", required = false) MultipartFile imagen,
                          RedirectAttributes ra) {

        if (br.hasErrors()) {
            model.addAttribute("generos", generoService.findAll());
            model.addAttribute("actores", actorService.findAll());
            model.addAttribute("ids", ids == null ? "" : ids);
            model.addAttribute("titulo", (pelicula.getId() == null) ? "Nueva Película" : "Editar Película");
            return "pelicula";
        }

        // Imagen
        if (imagen != null && !imagen.isEmpty()) {
            String archivo = pelicula.getNombre() + getExtension(imagen.getOriginalFilename());
            pelicula.setImagen(archivo);
            try {
                archivoService.guardar(archivo, imagen.getInputStream());
            } catch (IOException e) {
                e.printStackTrace();
            }
        } else {
            if (pelicula.getId() == null && (pelicula.getImagen() == null || pelicula.getImagen().isBlank())) {
                pelicula.setImagen("_default.jpg");
            }
        }

        // Protagonistas
        if (ids != null && !ids.isBlank()) {
            List<Long> idsProtagonistas = Arrays.stream(ids.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .map(Long::parseLong)
                    .collect(Collectors.toList());
            List<Actor> protagonistas = actorService.findAllById(idsProtagonistas);
            pelicula.setProtagonistas(protagonistas);
        } else {
            pelicula.setProtagonistas(List.of());
        }

        service.save(pelicula);

        ra.addFlashAttribute("msj", "Película guardada");
        ra.addFlashAttribute("tipoMsj", "success");
        return "redirect:/listado";
    }

    private String getExtension(String archivo) {
        int i = archivo.lastIndexOf(".");
        return (i == -1) ? "" : archivo.substring(i);
    }

    // --------- HOME (catálogo paginado) ----------
    @GetMapping({"/", "/home", "/index"})
    public String home(Model model,
                       @RequestParam(name = "pagina", required = false, defaultValue = "0") Integer pagina) {
        PageRequest pr = PageRequest.of(pagina, 12);
        Page<Pelicula> page = service.findAll(pr);

        model.addAttribute("peliculas", page.getContent());

        if (page.getTotalPages() > 0) {
            List<Integer> paginas = IntStream.rangeClosed(1, page.getTotalPages()).boxed().toList();
            model.addAttribute("paginas", paginas);
        }

        model.addAttribute("actual", pagina + 1);
        model.addAttribute("titulo", "Catalogo de peliculas");
        return "home";
    }

    // --------- LISTADO (único: paginado + búsqueda + filtro) ----------
    @GetMapping("/listado")
    public String listado(@RequestParam(name = "page", defaultValue = "0") int page,
                          @RequestParam(name = "size", defaultValue = "5") int size,
                          @RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "generoId", required = false) Long generoId,
                          Model model,
                          @RequestParam(required = false) String msj,
                          @RequestParam(required = false) String tipoMsj) {

        var pageable = PageRequest.of(Math.max(page, 0), Math.max(size, 1));

        model.addAttribute("generos", generoService.findAll());

        var pagina = (generoId != null ? service.searchByGenero(q, generoId, pageable)
                                       : service.search(q, pageable));

        model.addAttribute("peliculas", pagina.getContent());
        model.addAttribute("pagina", pagina);
        model.addAttribute("current", page);
        model.addAttribute("titulo", "Listado de Películas");

        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("generoId", generoId);

        var total = pagina.getTotalPages();
        var pages = java.util.stream.IntStream.range(0, total).boxed().toList();
        model.addAttribute("pages", pages);

        if (msj != null && !msj.isBlank() && tipoMsj != null && !tipoMsj.isBlank()) {
            model.addAttribute("msj", msj);
            model.addAttribute("tipoMsj", tipoMsj);
        }

        return "listado";
    }

    // --------- ELIMINAR ----------
    @GetMapping("/pelicula/{id}/delete")
    public String eliminar(@PathVariable(name = "id") Long id,
                           RedirectAttributes redirectAtt) {
        service.delete(id);
        redirectAtt.addAttribute("msj", "La pelicula fue eliminada correctamente!!");
        redirectAtt.addAttribute("tipoMsj", "success");
        return "redirect:/listado";
    }
}
