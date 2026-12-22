#pragma once
#include <string>
#include <vector>

struct Book {
    std::string title, author, reader;
};

class Library {
    std::vector<Book> books;
    void save() const;
public:
    void show_loans() const;
    Library();
    void add_book(const std::string& title, const std::string& author);
    void show_catalog() const;
    void search_books(const std::string& query) const;
    void issue_book(int id, const std::string& reader);
    void return_book(int id);
private:
    void print_books(const std::string& query) const;

};

std::string ask(const std::string& prompt);

