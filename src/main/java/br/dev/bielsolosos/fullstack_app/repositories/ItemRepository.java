package br.dev.bielsolosos.fullstack_app.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import br.dev.bielsolosos.fullstack_app.entities.Item;

public interface ItemRepository extends JpaRepository<Item, Long> {

}
