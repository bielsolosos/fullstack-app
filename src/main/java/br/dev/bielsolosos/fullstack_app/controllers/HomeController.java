package br.dev.bielsolosos.fullstack_app.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import br.dev.bielsolosos.fullstack_app.entities.Item;
import br.dev.bielsolosos.fullstack_app.repositories.ItemRepository;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/")
@RequiredArgsConstructor
public class HomeController {

    private final ItemRepository repository;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("items", repository.findAll());

        return "index";
    }

    @PostMapping("/")
    public String home(String itemName) {
        Item item = Item.builder()
                .descricao("descrição padrão")
                .nome(itemName)
                .build();

        repository.save(item);
        return "redirect:/";
    }

}
