package br.dev.bielsolosos.fullstack_app.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;

import br.dev.bielsolosos.fullstack_app.entities.Item;
import br.dev.bielsolosos.fullstack_app.repositories.ItemRepository;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/")
@RequiredArgsConstructor
public class HomeController {

    private final ItemRepository repository;

    @GetMapping("/")
    public String landing() {
        return "index";
    }

    @GetMapping("/itens")
    public String itens(Model model) {
        model.addAttribute("items", repository.findAll());
        return "itens";
    }

    @PostMapping("/itens")
    public String adicionarItem(String itemName) {
        if (itemName != null && !itemName.trim().isEmpty()) {
            Item item = Item.builder()
                    .descricao("descrição padrão")
                    .nome(itemName.trim())
                    .build();
            repository.save(item);
        }
        return "redirect:/itens";
    }

    @PostMapping("/itens/delete/{id}")
    public String deletarItem(@PathVariable Long id) {
        repository.deleteById(id);
        return "redirect:/itens";
    }
}